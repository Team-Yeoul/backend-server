package com.example.metame_backend.global.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.reactivestreams.Publisher;
import org.reactivestreams.Subscriber;
import org.reactivestreams.Subscription;
import software.amazon.awssdk.core.async.SdkPublisher;
import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeAsyncClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.BedrockAgentRuntimeException;
import software.amazon.awssdk.services.bedrockagentruntime.model.FlowCompletionReason;
import software.amazon.awssdk.services.bedrockagentruntime.model.FlowOutputContent;
import software.amazon.awssdk.services.bedrockagentruntime.model.FlowResponseStream;
import software.amazon.awssdk.services.bedrockagentruntime.model.InvokeFlowRequest;
import software.amazon.awssdk.services.bedrockagentruntime.model.InvokeFlowResponse;
import software.amazon.awssdk.services.bedrockagentruntime.model.InvokeFlowResponseHandler;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * BedrockFlowClient 단위 테스트. 생성자가 만든 실제 SDK 클라이언트는 호출 전에 Mock으로 바꿔 끼우므로
 * 네트워크 요청이나 AWS 자격 증명 조회가 일어나지 않는다.
 */
@DisplayName("BedrockFlowClient 단위 테스트 (AWS SDK Mock)")
class BedrockFlowClientTest {

    private static final String FLOW_ID = "FLOW123";
    private static final String ALIAS_ID = "ALIAS456";

    // 운영 JacksonConfig와 같은 설정
    private final ObjectMapper objectMapper = new ObjectMapper()
            .findAndRegisterModules()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    private BedrockAgentRuntimeAsyncClient sdk;
    private BedrockFlowClient client;

    @BeforeEach
    void setUp() throws Exception {
        client = new BedrockFlowClient("ap-northeast-2", objectMapper);
        Field field = BedrockFlowClient.class.getDeclaredField("client");
        field.setAccessible(true);
        ((BedrockAgentRuntimeAsyncClient) field.get(client)).close();
        sdk = mock(BedrockAgentRuntimeAsyncClient.class);
        field.set(client, sdk);
    }

    @AfterEach
    void tearDown() {
        client.close();
    }

    /** SDK가 하는 순서대로 응답 → 이벤트 스트림 → 완료를 핸들러에 흘려보낸다. */
    private void sdkStreams(FlowResponseStream... events) {
        given(sdk.invokeFlow(any(InvokeFlowRequest.class), any(InvokeFlowResponseHandler.class)))
                .willAnswer(invocation -> {
                    InvokeFlowResponseHandler handler = invocation.getArgument(1);
                    handler.responseReceived(InvokeFlowResponse.builder().build());
                    handler.onEventStream(SdkPublisher.adapt(new ListPublisher<>(List.of(events))));
                    handler.complete();
                    return CompletableFuture.completedFuture(null);
                });
    }

    private static FlowResponseStream output(Document document) {
        return FlowResponseStream.flowOutputEventBuilder()
                .nodeName("FlowOutputNode")
                .content(FlowOutputContent.builder().document(document).build())
                .build();
    }

    private static FlowResponseStream completion(FlowCompletionReason reason) {
        return FlowResponseStream.flowCompletionEventBuilder().completionReason(reason).build();
    }

    private InvokeFlowRequest capturedRequest() {
        ArgumentCaptor<InvokeFlowRequest> request = ArgumentCaptor.forClass(InvokeFlowRequest.class);
        verify(sdk).invokeFlow(request.capture(), any(InvokeFlowResponseHandler.class));
        return request.getValue();
    }

    @Test
    @DisplayName("Flow ID와 Alias ID, 입력 노드 FlowInputNode/document로 객체를 JSON 직렬화해 보낸다")
    void sendsIdsInputNodeAndSerializedJson() throws Exception {
        sdkStreams(output(Document.fromString("{\"validation\":\"PASS\"}")), completion(FlowCompletionReason.SUCCESS));

        client.invoke(FLOW_ID, ALIAS_ID, Map.of("onboarding", Map.of("self_strength", "끈기")));

        InvokeFlowRequest request = capturedRequest();
        assertThat(request.flowIdentifier()).isEqualTo(FLOW_ID);
        assertThat(request.flowAliasIdentifier()).isEqualTo(ALIAS_ID);
        assertThat(request.inputs()).singleElement().satisfies(input -> {
            assertThat(input.nodeName()).isEqualTo("FlowInputNode");
            assertThat(input.nodeOutputName()).isEqualTo("document");
            String sent = input.content().document().asString();
            try {
                assertThat(objectMapper.readTree(sent))
                        .isEqualTo(objectMapper.readTree("{\"onboarding\":{\"self_strength\":\"끈기\"}}"));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }

    @Test
    @DisplayName("문자열 입력은 다시 직렬화하지 않고 그대로 보낸다")
    void sendsStringInputAsIs() {
        sdkStreams(output(Document.fromString("{\"validation\":\"PASS\"}")), completion(FlowCompletionReason.SUCCESS));

        client.invoke(FLOW_ID, ALIAS_ID, "오늘 발표를 망쳤다.");

        assertThat(capturedRequest().inputs().get(0).content().document().asString()).isEqualTo("오늘 발표를 망쳤다.");
    }

    @Test
    @DisplayName("문자열 출력 이벤트를 JSON으로 파싱해 반환한다")
    void parsesStringOutput() {
        sdkStreams(output(Document.fromString("{\"validation\":\"PASS\",\"final_output\":{\"x\":1}}")),
                completion(FlowCompletionReason.SUCCESS));

        JsonNode result = client.invoke(FLOW_ID, ALIAS_ID, "input");

        assertThat(result.path("validation").asText()).isEqualTo("PASS");
        assertThat(result.path("final_output").path("x").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("객체(Map) 문서 출력도 JSON으로 변환해 반환한다")
    void parsesObjectDocumentOutput() {
        Document document = Document.mapBuilder()
                .putString("validation", "FAIL")
                .putDocument("final_output", Document.mapBuilder().putString("question", "오늘은?").build())
                .build();
        sdkStreams(output(document), completion(FlowCompletionReason.SUCCESS));

        JsonNode result = client.invoke(FLOW_ID, ALIAS_ID, "input");

        assertThat(result.path("validation").asText()).isEqualTo("FAIL");
        assertThat(result.path("final_output").path("question").asText()).isEqualTo("오늘은?");
    }

    @Test
    @DisplayName("완료 사유가 SUCCESS가 아니면 예외를 던진다")
    void nonSuccessCompletion_throws() {
        sdkStreams(output(Document.fromString("{\"validation\":\"PASS\"}")),
                completion(FlowCompletionReason.UNKNOWN_TO_SDK_VERSION));

        assertThatThrownBy(() -> client.invoke(FLOW_ID, ALIAS_ID, "input"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bedrock Flow invocation failed")
                .rootCause().hasMessage("Bedrock Flow did not complete successfully");
    }

    @Test
    @DisplayName("완료 이벤트가 오지 않으면 예외를 던진다")
    void missingCompletion_throws() {
        sdkStreams(output(Document.fromString("{\"validation\":\"PASS\"}")));

        assertThatThrownBy(() -> client.invoke(FLOW_ID, ALIAS_ID, "input"))
                .isInstanceOf(IllegalStateException.class)
                .rootCause().hasMessage("Bedrock Flow did not complete successfully");
    }

    @Test
    @DisplayName("출력 이벤트가 없거나 빈 문자열이면 예외를 던진다")
    void emptyOutput_throws() {
        sdkStreams(completion(FlowCompletionReason.SUCCESS));
        assertThatThrownBy(() -> client.invoke(FLOW_ID, ALIAS_ID, "input"))
                .rootCause().hasMessage("Bedrock Flow returned empty output");
    }

    @Test
    @DisplayName("출력이 공백 문자열이면 예외를 던진다")
    void blankOutput_throws() {
        sdkStreams(output(Document.fromString("   ")), completion(FlowCompletionReason.SUCCESS));
        assertThatThrownBy(() -> client.invoke(FLOW_ID, ALIAS_ID, "input"))
                .rootCause().hasMessage("Bedrock Flow returned empty output");
    }

    @Test
    @DisplayName("출력이 JSON이 아니면 예외를 던진다")
    void nonJsonOutput_throws() {
        sdkStreams(output(Document.fromString("죄송합니다. 질문을 만들 수 없습니다.")),
                completion(FlowCompletionReason.SUCCESS));
        assertThatThrownBy(() -> client.invoke(FLOW_ID, ALIAS_ID, "input"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bedrock Flow invocation failed");
    }

    private JsonNode invokeWithOutput(String raw) {
        sdkStreams(output(Document.fromString(raw)), completion(FlowCompletionReason.SUCCESS));
        return client.invoke(FLOW_ID, ALIAS_ID, "input");
    }

    private static final String PASS_JSON = "{\"validation\":\"PASS\",\"final_output\":{\"x\":1}}";

    @Test
    @DisplayName("일반 JSON 응답은 코드블록 처리와 무관하게 그대로 파싱한다")
    void plainJson_parsed() throws Exception {
        assertThat(invokeWithOutput(PASS_JSON)).isEqualTo(objectMapper.readTree(PASS_JSON));
    }

    @Test
    @DisplayName("응답 전체가 ```json 코드블록이면 바깥 펜스를 벗기고 파싱한다 (실제 Onboarding Flow 응답 형태)")
    void jsonFencedOutput_parsed() throws Exception {
        assertThat(invokeWithOutput("```json\n" + PASS_JSON + "\n```")).isEqualTo(objectMapper.readTree(PASS_JSON));
    }

    @Test
    @DisplayName("언어 지정 없는 ``` 코드블록도 벗기고 파싱한다")
    void bareFencedOutput_parsed() throws Exception {
        assertThat(invokeWithOutput("```\n" + PASS_JSON + "\n```")).isEqualTo(objectMapper.readTree(PASS_JSON));
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            "  \n\t{\"validation\":\"PASS\",\"final_output\":{\"x\":1}}\n\n  ",
            "\n\n```json\n{\"validation\":\"PASS\",\"final_output\":{\"x\":1}}\n```\n  ",
            "```json  \r\n  {\"validation\":\"PASS\",\"final_output\":{\"x\":1}}  \r\n```",
            "```json\n{\n  \"validation\": \"PASS\",\n  \"final_output\": {\"x\": 1}\n}```"
    })
    @DisplayName("앞뒤 공백·줄바꿈(CRLF 포함)은 무시하고 파싱한다")
    void surroundingWhitespace_parsed(String raw) throws Exception {
        assertThat(invokeWithOutput(raw)).isEqualTo(objectMapper.readTree(PASS_JSON));
    }

    @Test
    @DisplayName("코드블록 안의 JSON이 잘못됐으면 성공으로 처리하지 않고 예외를 던진다")
    void invalidJsonInsideFence_throws() {
        assertThatThrownBy(() -> invokeWithOutput("```json\n{\"validation\":\"PASS\",}\n```"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bedrock Flow invocation failed")
                .rootCause().hasMessageStartingWith("Bedrock Flow returned invalid JSON output");
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            "```json\n{\"validation\":\"PASS\"}",
            "{\"validation\":\"PASS\"}\n```",
            "```json\n{\"validation\":\"PASS\"}\n``",
            "```jsonc\n{\"validation\":\"PASS\"}\n```"
    })
    @DisplayName("불완전한 코드블록(닫는 펜스 없음·여는 펜스 없음·잘못된 펜스)은 예외를 던진다")
    void incompleteFence_throws(String raw) {
        assertThatThrownBy(() -> invokeWithOutput(raw))
                .isInstanceOf(IllegalStateException.class)
                .rootCause().hasMessageStartingWith("Bedrock Flow returned invalid JSON output");
    }

    @Test
    @DisplayName("코드블록 안이 비어 있으면 빈 응답으로 보고 예외를 던진다")
    void emptyFence_throws() {
        assertThatThrownBy(() -> invokeWithOutput("```json\n\n```"))
                .rootCause().hasMessage("Bedrock Flow returned empty output");
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            "다음은 결과입니다.\n```json\n{\"validation\":\"PASS\"}\n```",
            "```json\n{\"validation\":\"PASS\"}\n```\n위 결과를 참고하세요.",
            "{\"validation\":\"PASS\"}\n위 결과를 참고하세요.",
            "```json\n{\"validation\":\"PASS\"}\n```\n```json\n{\"validation\":\"FAIL\"}\n```",
            "{\"validation\":\"PASS\"} {\"validation\":\"FAIL\"}"
    })
    @DisplayName("JSON 바깥에 설명문이나 다른 블록이 있으면 일부만 골라 쓰지 않고 예외를 던진다")
    void textOutsideJson_throws(String raw) {
        assertThatThrownBy(() -> invokeWithOutput(raw))
                .isInstanceOf(IllegalStateException.class)
                .rootCause().hasMessageStartingWith("Bedrock Flow returned invalid JSON output");
    }

    @Test
    @DisplayName("파싱 실패 예외(원인 포함)에 응답 내용이 들어가지 않는다 (로그 노출 방지)")
    void parseFailure_doesNotExposeResponseText() {
        String secret = "민감한사용자원문";

        assertThatThrownBy(() -> invokeWithOutput("{\"validation\":\"PASS\"}\n" + secret))
                .satisfies(e -> {
                    for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                        assertThat(String.valueOf(cause.getMessage())).doesNotContain(secret);
                    }
                })
                .cause().hasNoCause();
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            // Objective Mirror
            "{\"validation\":\"PASS\",\"errors\":[],\"final_output\":{\"objective_observation\":\"사용자는 보고서를 제출했다고 기록했다.\",\"fact_preserved\":true,\"monster_mapping\":null},\"corrected_output\":null}",
            // Daily Question
            "{\"validation\":\"FAIL\",\"errors\":[\"질문이 두 개\"],\"final_output\":{\"question\":\"오늘 가장 오래 머문 장면은 무엇이었나요?\"},\"corrected_output\":{\"question\":\"오늘 가장 오래 머문 장면은 무엇이었나요?\"}}",
            // ReportMe (본문에 백틱이 들어 있어도 그대로 둔다)
            "{\"validation\":\"PASS\",\"final_output\":{\"summary\":\"코드블록 ``` 표기는 그대로\",\"items\":[1,2,3]}}"
    })
    @DisplayName("다른 Flow의 정상 JSON 응답은 이전과 같은 결과로 파싱된다")
    void otherFlowsJson_parsedUnchanged(String raw) throws Exception {
        assertThat(invokeWithOutput(raw)).isEqualTo(objectMapper.readTree(raw));
    }

    @Test
    @DisplayName("응답이 대기 한도 안에 끝나지 않으면 타임아웃 예외를 던지고 진행 중인 호출을 취소한다")
    void timeout_throwsAndCancels() {
        CompletableFuture<Void> neverCompletes = new CompletableFuture<>();
        given(sdk.invokeFlow(any(InvokeFlowRequest.class), any(InvokeFlowResponseHandler.class)))
                .willReturn(neverCompletes);

        assertThatThrownBy(() -> client.invoke(FLOW_ID, ALIAS_ID, "input", Duration.ofMillis(200)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bedrock Flow invocation timed out after 0s");
        assertThat(neverCompletes).isCancelled();
    }

    @Test
    @DisplayName("AWS SDK 예외(권한 거부 등)는 IllegalStateException으로 감싸 던진다")
    void sdkException_isWrapped() {
        given(sdk.invokeFlow(any(InvokeFlowRequest.class), any(InvokeFlowResponseHandler.class)))
                .willReturn(CompletableFuture.failedFuture(
                        BedrockAgentRuntimeException.builder().message("AccessDenied").statusCode(403).build()));

        assertThatThrownBy(() -> client.invoke(FLOW_ID, ALIAS_ID, "input"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bedrock Flow invocation failed")
                .rootCause().isInstanceOf(BedrockAgentRuntimeException.class);
    }

    @Test
    @DisplayName("호출마다 상태가 분리되어, 앞선 Flow 결과가 다음 Flow 호출에 섞이지 않는다")
    void invocationsDoNotShareState() {
        given(sdk.invokeFlow(any(InvokeFlowRequest.class), any(InvokeFlowResponseHandler.class)))
                .willAnswer(invocation -> {
                    InvokeFlowResponseHandler handler = invocation.getArgument(1);
                    handler.responseReceived(InvokeFlowResponse.builder().build());
                    handler.onEventStream(SdkPublisher.adapt(new ListPublisher<>(List.of(
                            output(Document.fromString("{\"flow\":\"first\"}")),
                            completion(FlowCompletionReason.SUCCESS)))));
                    handler.complete();
                    return CompletableFuture.completedFuture(null);
                })
                .willAnswer(invocation -> {
                    InvokeFlowResponseHandler handler = invocation.getArgument(1);
                    handler.responseReceived(InvokeFlowResponse.builder().build());
                    handler.onEventStream(SdkPublisher.adapt(new ListPublisher<>(List.of(
                            completion(FlowCompletionReason.SUCCESS)))));
                    handler.complete();
                    return CompletableFuture.completedFuture(null);
                });

        assertThat(client.invoke("FLOW_A", ALIAS_ID, "a").path("flow").asText()).isEqualTo("first");
        assertThatThrownBy(() -> client.invoke("FLOW_B", ALIAS_ID, "b"))
                .rootCause().hasMessage("Bedrock Flow returned empty output");
    }

    /** 요청 수만큼 동기적으로 내보내는 최소 Publisher (재진입 안전). */
    private static final class ListPublisher<T> implements Publisher<T> {
        private final List<T> items;

        ListPublisher(List<T> items) {
            this.items = items;
        }

        @Override
        public void subscribe(Subscriber<? super T> subscriber) {
            subscriber.onSubscribe(new Subscription() {
                private int index;
                private long demand;
                private boolean emitting;
                private boolean done;

                @Override
                public void request(long n) {
                    demand += n;
                    if (emitting) {
                        return;
                    }
                    emitting = true;
                    while (demand > 0 && index < items.size()) {
                        demand--;
                        subscriber.onNext(items.get(index++));
                    }
                    if (index >= items.size() && !done) {
                        done = true;
                        subscriber.onComplete();
                    }
                    emitting = false;
                }

                @Override
                public void cancel() {
                    done = true;
                    index = items.size();
                }
            });
        }
    }
}
