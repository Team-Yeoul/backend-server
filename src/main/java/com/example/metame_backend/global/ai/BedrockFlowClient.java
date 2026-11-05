package com.example.metame_backend.global.ai;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeAsyncClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.*;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockFlowClient {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(90);
    // 응답 전체가 하나의 코드블록(```json 또는 ```)일 때만 일치한다. 닫는 펜스가 없거나 바깥에 글이 있으면 일치하지 않는다
    private static final Pattern WHOLE_CODE_FENCE =
            Pattern.compile("\\A```(?:json)?[ \\t]*\\R(.*?)\\R?```\\z", Pattern.DOTALL);

    private final BedrockAgentRuntimeAsyncClient client;
    private final ObjectMapper objectMapper;

    public BedrockFlowClient(
            @Value("${ai.bedrock.region}") String region,
            ObjectMapper objectMapper
    ) {
        this.client = BedrockAgentRuntimeAsyncClient.builder()
                .region(Region.of(region))
                .build();

        this.objectMapper = objectMapper;
    }

    public JsonNode invoke(String flowId, String aliasId, Object context) {
        return invoke(flowId, aliasId, context, DEFAULT_TIMEOUT);
    }

    // 호출별 대기 한도. 한도를 넘기면 스트림을 취소해 응답을 더 기다리지 않는다
    public JsonNode invoke(String flowId, String aliasId, Object context, Duration timeout) {
        CompletableFuture<Void> invocation = null;
        try {
            String inputJson = context instanceof String text
                    ? text
                    : objectMapper.writeValueAsString(context);

            InvokeFlowRequest request = InvokeFlowRequest.builder()
                    .flowIdentifier(flowId)
                    .flowAliasIdentifier(aliasId)
                    .inputs(FlowInput.builder()
                            .nodeName("FlowInputNode")
                            .nodeOutputName("document")
                            .content(FlowInputContent.fromDocument(
                                    Document.fromString(inputJson)
                            ))
                            .build())
                    .build();

            AtomicReference<String> output = new AtomicReference<>();
            AtomicReference<FlowCompletionReason> completion =
                    new AtomicReference<>();

            InvokeFlowResponseHandler handler =
                    InvokeFlowResponseHandler.builder()
                            .subscriber(
                                    InvokeFlowResponseHandler.Visitor.builder()
                                            .onFlowOutputEvent(event -> {
                                                Document document =
                                                        event.content().document();

                                                if (document != null) {
                                                    output.set(document.isString()
                                                            ? document.asString()
                                                            : objectMapper.valueToTree(
                                                                    document.unwrap()
                                                            ).toString());
                                                }
                                            })
                                            .onFlowCompletionEvent(event ->
                                                    completion.set(
                                                            event.completionReason()
                                                    )
                                            )
                                            .build()
                            )
                            .build();

            invocation = client.invokeFlow(request, handler);
            invocation.get(timeout.toMillis(), TimeUnit.MILLISECONDS);

            if (completion.get() != FlowCompletionReason.SUCCESS) {
                throw new IllegalStateException(
                        "Bedrock Flow did not complete successfully"
                );
            }

            if (output.get() == null || output.get().isBlank()) {
                throw new IllegalStateException(
                        "Bedrock Flow returned empty output"
                );
            }

            return parseOutput(output.get());

        } catch (TimeoutException e) {
            invocation.cancel(true);
            throw new IllegalStateException(
                    "Bedrock Flow invocation timed out after " + timeout.toSeconds() + "s", e
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Bedrock Flow invocation interrupted", e
            );
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Bedrock Flow invocation failed", e
            );
        }
    }

    // 모델이 "코드블록 금지" 지시를 어기고 JSON 전체를 ```json ... ```으로 감싸 보내는 경우가 있다 (실제 Onboarding Flow 응답).
    // 응답 전체가 코드블록 하나일 때만 바깥 펜스를 벗긴다. 응답 일부를 골라내 JSON으로 쓰지는 않는다
    JsonNode parseOutput(String raw) {
        String json = raw.strip();
        Matcher fenced = WHOLE_CODE_FENCE.matcher(json);
        if (fenced.matches()) {
            json = fenced.group(1);
        }
        if (json.isBlank()) {
            throw new IllegalStateException("Bedrock Flow returned empty output");
        }
        try {
            // JSON 뒤에 설명문이 붙어 있으면 앞의 JSON만 받아들이지 않고 실패로 본다
            return objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(json);
        } catch (JsonProcessingException e) {
            // Jackson 메시지에는 응답 일부가 들어갈 수 있어 원인 예외를 붙이지 않고 위치만 남긴다
            JsonLocation location = e.getLocation();
            throw new IllegalStateException(location == null
                    ? "Bedrock Flow returned invalid JSON output"
                    : "Bedrock Flow returned invalid JSON output at line %d, column %d"
                            .formatted(location.getLineNr(), location.getColumnNr()));
        }
    }

    @PreDestroy
    public void close() {
        client.close();
    }
}