package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterRepository;
import com.example.metame_backend.domain.objective.support.FakeUserMonsterRepository;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.ai_client.BedrockAIGenerationClient;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.support.FakeAccuracyLogRepository;
import com.example.metame_backend.domain.user.support.FakeUserProfileRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

/**
 * OnboardingService + 실제 BedrockAIGenerationClient(Flow 활성화)로, Flow 결과·오류가 저장 결과까지
 * 어떻게 이어지는지 확인한다. AWS 호출은 BedrockFlowClient/BedrockClaudeClient Mock으로 대체한다.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("온보딩 Flow → 서비스 저장 흐름 테스트")
class OnboardingFlowFallbackTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    // 강점 "끈기"를 인용한 대체 문장 (FirstSentencePolicy.fallback)
    private static final String FALLBACK = "나는 '끈기'를 강점으로 꼽은 사람이다.";

    @Mock private BedrockClaudeClient bedrockClaudeClient;
    @Mock private BedrockFlowClient bedrockFlowClient;

    private FakeUserRepository users;
    private FakeUserProfileRepository profiles;
    private OnboardingService service;

    private final UUID userA = UUID.randomUUID();
    private final UUID userB = UUID.randomUUID();
    private final OnboardingRequest request = new OnboardingRequest(
            "나는 꾸준히 배우는 사람이다", "끈기", "차분하다", "그림", null);

    @BeforeEach
    void setUp() {
        users = new FakeUserRepository();
        profiles = new FakeUserProfileRepository();
        FakeMirrorMonsterRepository monsters = new FakeMirrorMonsterRepository();
        monsters.save(MirrorMonster.builder()
                .monsterCode(MonsterCode.PROCRASTINATION).monsterDescription("미루기")
                .stageTitles(Map.of("1", "칭호")).category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of("PROCRASTINATION"), "min_count", 1))
                .build());

        BedrockAIGenerationClient ai = new BedrockAIGenerationClient(bedrockClaudeClient, bedrockFlowClient);
        ReflectionTestUtils.setField(ai, "onboardingFlowEnabled", true);
        ReflectionTestUtils.setField(ai, "onboardingFlowId", "S8JF912AN0");
        ReflectionTestUtils.setField(ai, "onboardingAliasId", "QFWY1QE7YP");

        service = new OnboardingService(users, profiles, new FakeAccuracyLogRepository(), ai,
                monsters, new FakeUserMonsterRepository(monsters),
                org.springframework.transaction.support.TransactionOperations.withoutTransaction());
        register(userA);
        register(userB);
    }

    private void register(UUID userId) {
        users.save(User.builder().userId(userId).email(userId + "@example.com").passwordHash("hash")
                .role(UserRole.USER).birthDate(LocalDate.of(2000, 1, 1)).build());
    }

    @Test
    @DisplayName("Flow PASS 결과의 첫 문장이 프로필에 저장되고 조회된다")
    void flowSentenceIsSaved() throws Exception {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willReturn(MAPPER.readTree("""
                {"validation":"PASS","final_output":{"first_sentence":"나는 끈기 있게 배우는 사람이다.",
                 "status":"INITIAL_HYPOTHESIS","confidence":0.3,"evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}}}"""));

        assertThat(service.submitOnboarding(userA, request).aiFirstSentence()).isEqualTo("나는 끈기 있게 배우는 사람이다.");
        assertThat(service.getOnboardingResult(userA).aiFirstSentence()).isEqualTo("나는 끈기 있게 배우는 사람이다.");
    }

    @Test
    @DisplayName("Flow가 타임아웃/오류를 내면 대체 문장으로 저장되어 온보딩이 완료된다")
    void flowFailure_savesFallbackSentence() {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any()))
                .willThrow(new IllegalStateException("Bedrock Flow invocation timed out after 90s"));

        assertThat(service.submitOnboarding(userA, request).aiFirstSentence()).isEqualTo(FALLBACK);
        assertThat(profiles.findByUserId(userA)).isPresent();
    }

    @Test
    @DisplayName("Flow 출력 검증에 실패(신뢰도 범위 밖)해도 대체 문장으로 저장된다")
    void invalidFlowOutput_savesFallbackSentence() throws Exception {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willReturn(MAPPER.readTree("""
                {"validation":"PASS","final_output":{"first_sentence":"나는 확신에 찬 사람이다.",
                 "status":"INITIAL_HYPOTHESIS","confidence":0.9,"evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}}}"""));

        assertThat(service.submitOnboarding(userA, request).aiFirstSentence()).isEqualTo(FALLBACK);
    }

    @Test
    @DisplayName("FAIL인데 final_output과 corrected_output이 다르면 Flow 문장을 쓰지 않고 대체 문장으로 저장한다")
    void failMismatch_savesFallbackSentence() throws Exception {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willReturn(MAPPER.readTree("""
                {"validation":"FAIL","errors":["x"],
                 "final_output":{"first_sentence":"나는 검증 전 문장인 사람이다.","status":"INITIAL_HYPOTHESIS","confidence":0.3,"evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}},
                 "corrected_output":{"first_sentence":"나는 수정된 문장인 사람이다.","status":"INITIAL_HYPOTHESIS","confidence":0.3,"evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}}}"""));

        String sentence = service.submitOnboarding(userA, request).aiFirstSentence();

        assertThat(sentence).isEqualTo(FALLBACK);
        assertThat(service.getOnboardingResult(userA).aiFirstSentence()).isEqualTo(sentence);
    }

    @Test
    @DisplayName("FAIL이고 수정 결과가 일치하면 수정된 Flow 문장이 저장된다")
    void failMatch_savesCorrectedSentence() throws Exception {
        String corrected = "{\"first_sentence\":\"나는 꾸준히 그림을 배우는 사람이다.\",\"status\":\"INITIAL_HYPOTHESIS\",\"confidence\":0.3,\"evidence\":{\"self_strength\":\"근거\",\"others_feedback\":\"근거\",\"self_interest\":\"근거\"}}";
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willReturn(MAPPER.readTree(
                "{\"validation\":\"FAIL\",\"errors\":[\"x\"],\"final_output\":" + corrected + ",\"corrected_output\":" + corrected + "}"));

        assertThat(service.submitOnboarding(userA, request).aiFirstSentence()).isEqualTo("나는 꾸준히 그림을 배우는 사람이다.");
    }

    @Test
    @DisplayName("Flow 응답 JSON 오류로 BedrockFlowClient가 실패해도 대체 문장으로 저장된다")
    void invalidJson_savesFallbackSentence() {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any()))
                .willThrow(new IllegalStateException("Bedrock Flow invocation failed"));

        assertThat(service.submitOnboarding(userA, request).aiFirstSentence()).isEqualTo(FALLBACK);
    }

    @Test
    @DisplayName("한 사용자의 온보딩 결과는 다른 사용자 조회에 나타나지 않는다")
    void resultsAreIsolatedPerUser() {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any()))
                .willThrow(new IllegalStateException("Bedrock Flow invocation failed"));
        service.submitOnboarding(userA, request);

        assertThatThrownBy(() -> service.getOnboardingResult(userB))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ONBOARDING_NOT_FOUND));
        assertThat(profiles.findByUserId(userB)).isEmpty();
    }
}
