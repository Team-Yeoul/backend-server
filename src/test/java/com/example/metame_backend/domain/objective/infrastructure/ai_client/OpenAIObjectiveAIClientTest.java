package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 기존 OpenAI 경로(ai.provider=openai, 기본값) 회귀 테스트. 네트워크 없이 WebClient의 교환 함수만 바꿔 OpenAI 응답을 흉내 낸다.
 * 프롬프트·응답 해석을 Bedrock 클라이언트와 공유하도록 옮긴 뒤에도 같은 결과가 나오는지 본다.
 */
@DisplayName("OpenAI 객관화 경로 회귀")
class OpenAIObjectiveAIClientTest {

    private static final String ORIGINAL = "팀장 때문에 회의가 늦어졌다. 내가 왜 그걸 참았는지 모르겠다.";

    private final AtomicInteger calls = new AtomicInteger();
    private OpenAIObjectiveAIClient client;

    @BeforeEach
    void setUp() {
        client = new OpenAIObjectiveAIClient("test-key-not-real", "gpt-4o-mini", new ObjectMapper());
    }

    private void openAiReplies(String content) {
        String body = """
                {"id":"x","object":"chat.completion","created":0,"model":"gpt-4o-mini",
                 "choices":[{"index":0,"message":{"role":"assistant","content":%s},"finish_reason":"stop"}]}
                """.formatted(JsonNodeFactory.instance.textNode(content));
        ReflectionTestUtils.setField(client, "webClient", WebClient.builder().exchangeFunction(request -> {
            calls.incrementAndGet();
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE).body(body).build());
        }).build());
    }

    @Test
    @DisplayName("코드블록으로 감싼 응답도 해석하고, 검증을 통과한 문장과 알려진 태그(1회 이상)만 돌려준다")
    void parsesFencedResponse() {
        openAiReplies("""
                ```json
                {"objective_fact":"사용자는 팀장 때문에 회의가 늦어졌다고 기록했습니다.",
                 "tag_counts":{"EXTERNAL_BLAME":1,"EMOTION_SUPPRESSION":1,"PROCRASTINATION":0,"NOT_A_TAG":3}}
                ```""");

        ObjectiveAnalysisResult result = client.analyze(ORIGINAL);

        assertThat(calls).hasValue(1);
        assertThat(result.objectiveFact()).isEqualTo("사용자는 팀장 때문에 회의가 늦어졌다고 기록했습니다.");
        assertThat(result.tagOccurrences())
                .isEqualTo(Map.of(MonsterCode.EXTERNAL_BLAME, 1, MonsterCode.EMOTION_SUPPRESSION, 1));
    }

    @Test
    @DisplayName("원문에 없는 시간·숫자를 덧붙인 문장은 쓰지 않고(null) 태그는 유지한다")
    void rejectsAddedFacts() {
        openAiReplies("{\"objective_fact\":\"사용자는 어제 오후 팀장 때문에 회의가 2시간 늦어졌다고 기록했습니다.\","
                + "\"tag_counts\":{\"EXTERNAL_BLAME\":1}}");

        ObjectiveAnalysisResult result = client.analyze(ORIGINAL);

        assertThat(result.objectiveFact()).isNull();
        assertThat(result.tagOccurrences()).containsEntry(MonsterCode.EXTERNAL_BLAME, 1);
    }

    @Test
    @DisplayName("OpenAI 호출이 실패하면 문장은 null이고(원문·Stub 문장으로 대신하지 않음) 태그는 Stub 키워드 집계로 대체한다")
    void failureFallsBackToKeywordTagsWithoutFact() {
        ReflectionTestUtils.setField(client, "webClient", WebClient.builder().exchangeFunction(request ->
                Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build())).build());

        ObjectiveAnalysisResult result = client.analyze(ORIGINAL);

        assertThat(result.objectiveFact()).isNull();
        // "때문에" → EXTERNAL_BLAME, "내가 왜" → SELF_BLAME. "참았는지"는 키워드 "참았다"와 달라 세지 않는다
        assertThat(result.tagOccurrences())
                .isEqualTo(Map.of(MonsterCode.EXTERNAL_BLAME, 1, MonsterCode.SELF_BLAME, 1));
    }
}
