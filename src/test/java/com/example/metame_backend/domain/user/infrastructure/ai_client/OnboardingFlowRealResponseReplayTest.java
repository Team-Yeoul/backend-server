package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterRepository;
import com.example.metame_backend.domain.objective.support.FakeUserMonsterRepository;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.domain.user.application.service.OnboardingService;
import com.example.metame_backend.domain.user.domain.FirstSentencePolicy;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.support.FakeAccuracyLogRepository;
import com.example.metame_backend.domain.user.support.FakeUserProfileRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Flux;
import software.amazon.awssdk.core.async.SdkPublisher;
import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.services.bedrockagentruntime.BedrockAgentRuntimeAsyncClient;
import software.amazon.awssdk.services.bedrockagentruntime.model.FlowCompletionReason;
import software.amazon.awssdk.services.bedrockagentruntime.model.FlowOutputContent;
import software.amazon.awssdk.services.bedrockagentruntime.model.FlowResponseStream;
import software.amazon.awssdk.services.bedrockagentruntime.model.InvokeFlowRequest;
import software.amazon.awssdk.services.bedrockagentruntime.model.InvokeFlowResponse;
import software.amazon.awssdk.services.bedrockagentruntime.model.InvokeFlowResponseHandler;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 실제 Onboarding Flow(S8JF912AN0, 별칭 버전 3)가 반환한 응답 원본을 재생한다. AWS는 호출하지 않는다(SDK Mock).
 * <p>
 * 원본은 가상 온보딩 데이터로 1회 호출해 받은 것으로, Sonnet이 JSON 전체를 ```json 코드블록으로 감싸 보냈다.
 * 수정 전에는 BedrockFlowClient가 JsonParseException으로 실패해 온보딩이 항상 대체 문장으로 저장됐다.
 */
@DisplayName("Onboarding Flow 실제 응답 재생 테스트")
class OnboardingFlowRealResponseReplayTest {

    private static final String FIXTURE = "/bedrock-flow/onboarding-v3-pass-fenced.txt";
    private static final String EXPECTED_SENTENCE = "새로운 것을 배울 때 순서를 정리하고 시작하려는 모습을 보이고 있으며, "
            + "현재 보드게임 규칙 설명에 관심을 두고 있는 것으로 보여요. "
            + "주변에서는 회의 내용을 깔끔하게 정리하는 모습을 긍정적으로 평가한 것으로 나타났어요.";

    // 운영 JacksonConfig와 같은 설정
    private final ObjectMapper objectMapper = new ObjectMapper()
            .findAndRegisterModules()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    private BedrockFlowClient flowClient;
    private BedrockClaudeClient claude;
    private BedrockAIGenerationClient onboarding;

    @BeforeEach
    void setUp() throws Exception {
        flowClient = new BedrockFlowClient("ap-northeast-2", objectMapper);
        ((BedrockAgentRuntimeAsyncClient) ReflectionTestUtils.getField(flowClient, "client")).close();
        BedrockAgentRuntimeAsyncClient sdk = mock(BedrockAgentRuntimeAsyncClient.class);
        ReflectionTestUtils.setField(flowClient, "client", sdk);

        String raw;
        try (InputStream in = getClass().getResourceAsStream(FIXTURE)) {
            raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        given(sdk.invokeFlow(any(InvokeFlowRequest.class), any(InvokeFlowResponseHandler.class)))
                .willAnswer(invocation -> {
                    InvokeFlowResponseHandler handler = invocation.getArgument(1);
                    handler.responseReceived(InvokeFlowResponse.builder().build());
                    handler.onEventStream(SdkPublisher.adapt(Flux.just(
                            FlowResponseStream.flowOutputEventBuilder()
                                    .nodeName("FlowOutputNode_1")
                                    .content(FlowOutputContent.builder().document(Document.fromString(raw)).build())
                                    .build(),
                            FlowResponseStream.flowCompletionEventBuilder()
                                    .completionReason(FlowCompletionReason.SUCCESS).build())));
                    handler.complete();
                    return CompletableFuture.completedFuture(null);
                });

        claude = mock(BedrockClaudeClient.class);
        onboarding = new BedrockAIGenerationClient(claude, flowClient);
        ReflectionTestUtils.setField(onboarding, "onboardingFlowId", "S8JF912AN0");
        ReflectionTestUtils.setField(onboarding, "onboardingAliasId", "QFWY1QE7YP");
        ReflectionTestUtils.setField(onboarding, "onboardingFlowEnabled", true);
    }

    @AfterEach
    void tearDown() {
        flowClient.close();
    }

    @Test
    @DisplayName("원본 응답은 ```json 코드블록으로 감싸져 있다 (재생 대상 확인)")
    void fixtureIsFenced() throws Exception {
        try (InputStream in = getClass().getResourceAsStream(FIXTURE)) {
            String raw = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
            assertThat(raw).startsWith("```json").endsWith("```");
        }
    }

    @Test
    @DisplayName("BedrockFlowClient가 코드블록을 벗기고 PASS·errors·final_output·corrected_output을 파싱한다")
    void flowClientParsesRealResponse() {
        JsonNode result = flowClient.invoke("S8JF912AN0", "QFWY1QE7YP", "input");

        assertThat(result.path("validation").asText()).isEqualTo("PASS");
        assertThat(result.path("errors").isArray()).isTrue();
        assertThat(result.path("errors")).isEmpty();
        assertThat(result.path("corrected_output").isNull()).isTrue();
        JsonNode finalOutput = result.path("final_output");
        assertThat(finalOutput.path("first_sentence").asText()).isEqualTo(EXPECTED_SENTENCE);
        assertThat(finalOutput.path("evidence").has("self_strength")).isTrue();
        assertThat(finalOutput.path("evidence").has("others_feedback")).isTrue();
        assertThat(finalOutput.path("evidence").has("self_interest")).isTrue();
        assertThat(finalOutput.path("interpretation").isTextual()).isTrue();
        assertThat(finalOutput.path("confidence").asDouble()).isEqualTo(0.28);
        assertThat(finalOutput.path("status").asText()).isEqualTo("INITIAL_HYPOTHESIS");
    }

    @Test
    @DisplayName("Onboarding 검증(PASS·status·confidence 0.20~0.35)을 통과하고 first_sentence를 자르지 않고 그대로 돌려준다")
    void onboardingAcceptsRealResponse() {
        String sentence = onboarding.generateFirstSentence(new FirstSentenceInput(
                "가상 온보딩 답변",
                "처음 해보는 일도 순서를 먼저 정리해 보고 시작하는 편이라고 생각한다.",
                "동아리 친구들이 회의 내용을 깔끔하게 정리해 준다고 말해 준다.",
                "요즘 보드게임 규칙을 익혀서 친구들에게 설명하는 것에 관심이 있다."));

        assertThat(sentence).isEqualTo(EXPECTED_SENTENCE);
        verifyNoInteractions(claude);
    }

    @Test
    @DisplayName("서비스 경로: 실제 Flow 문장은 첫 문장 계약(\"나는 …사람이다.\", 50자, 한 문장) 위반이라 저장하지 않고, 기존 대체 문장 정책으로 저장한다")
    void serviceRejectsRealFlowSentenceByContract() {
        FakeUserRepository users = new FakeUserRepository();
        FakeUserProfileRepository profiles = new FakeUserProfileRepository();
        FakeMirrorMonsterRepository monsters = new FakeMirrorMonsterRepository();
        monsters.save(MirrorMonster.builder()
                .monsterCode(MonsterCode.PROCRASTINATION).monsterDescription("미루기")
                .stageTitles(java.util.Map.of("1", "칭호")).category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(java.util.Map.of("tags", java.util.List.of("PROCRASTINATION"), "min_count", 1))
                .build());
        UUID userId = UUID.randomUUID();
        users.save(User.builder().userId(userId).email(userId + "@example.invalid").passwordHash("hash")
                .role(UserRole.USER).birthDate(LocalDate.of(2000, 1, 1)).build());
        OnboardingService service = new OnboardingService(users, profiles, new FakeAccuracyLogRepository(), onboarding,
                monsters, new FakeUserMonsterRepository(monsters),
                org.springframework.transaction.support.TransactionOperations.withoutTransaction());
        String strength = "처음 해보는 일도 순서를 먼저 정리해 보고 시작하는 편이라고 생각한다.";

        String saved = service.submitOnboarding(userId, new OnboardingRequest(
                "나는 순서를 정리하고 시작하는 사람이다", strength,
                "동아리 친구들이 회의 내용을 깔끔하게 정리해 준다고 말해 준다.",
                "요즘 보드게임 규칙을 익혀서 친구들에게 설명하는 것에 관심이 있다.", null)).aiFirstSentence();

        assertThat(saved).isNotEqualTo(EXPECTED_SENTENCE).isEqualTo(FirstSentencePolicy.DEFAULT_SENTENCE); // 강점(37자)을 인용하면 50자를 넘어 고정 문장
        assertThat(service.getOnboardingResult(userId).aiFirstSentence()).isEqualTo(saved);
    }
}
