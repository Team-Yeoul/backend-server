package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.ai_client.StubAIGenerationClient;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.domain.user.support.FakeAccuracyLogRepository;
import com.example.metame_backend.domain.user.support.FakeUserProfileRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("OnboardingService 단위 테스트")
class OnboardingServiceTest {

    private FakeUserRepository userRepository;
    private FakeUserProfileRepository userProfileRepository;
    private FakeAccuracyLogRepository accuracyLogRepository;
    private OnboardingService onboardingService;

    private UUID testUserId;
    private OnboardingRequest testRequest;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        userProfileRepository = new FakeUserProfileRepository();
        accuracyLogRepository = new FakeAccuracyLogRepository();

        // StubAIGenerationClient: 실제 LLM 대신 결정적 문자열 반환 (외부 AI API 대체)
        onboardingService = new OnboardingService(
                userRepository, userProfileRepository, accuracyLogRepository, new StubAIGenerationClient());

        testUserId = UUID.randomUUID();
        testRequest = new OnboardingRequest(
                "나는 성장하는 사람이다",
                "문제 해결 능력",
                "침착하다",
                "코딩"
        );
    }

    private void registerUser(UUID userId) {
        userRepository.save(UserEntity.builder()
                .userId(userId)
                .email("user@example.com")
                .passwordHash("hash")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(2000, 1, 1))
                .subscriptionTier(SubscriptionTier.FREE)
                .build());
    }

    @Nested
    @DisplayName("온보딩 제출")
    class SubmitOnboarding {

        @Test
        @DisplayName("정상적인 온보딩 제출 시 초기 정확도(12%)와 AI 문장이 반환된다")
        void success() {
            registerUser(testUserId);

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.accuracyPercent()).isEqualTo(12);
            assertThat(response.aiFirstSentence()).isNotBlank();
        }

        @Test
        @DisplayName("온보딩 제출 후 getOnboardingResult 호출 시 동일한 AI 문장을 반환한다")
        void submitThenGet_returnsSameAiSentence() {
            registerUser(testUserId);
            OnboardingResultResponse submitted = onboardingService.submitOnboarding(testUserId, testRequest);

            OnboardingResultResponse result = onboardingService.getOnboardingResult(testUserId);

            assertThat(result.aiFirstSentence()).isEqualTo(submitted.aiFirstSentence());
        }

        @Test
        @DisplayName("존재하지 않는 사용자의 온보딩 제출 시 USER_NOT_FOUND 예외가 발생한다")
        void userNotFound_throwsException() {
            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, testRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.USER_NOT_FOUND));
        }

        @Test
        @DisplayName("이미 온보딩을 완료한 사용자가 다시 제출 시 ONBOARDING_ALREADY_SUBMITTED 예외가 발생한다")
        void alreadySubmitted_throwsException() {
            registerUser(testUserId);
            onboardingService.submitOnboarding(testUserId, testRequest);

            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, testRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.ONBOARDING_ALREADY_SUBMITTED));
        }
    }

    @Nested
    @DisplayName("온보딩 결과 조회")
    class GetOnboardingResult {

        @Test
        @DisplayName("온보딩 결과 조회 시 프로필의 AI 문장과 최신 정확도를 반환한다")
        void success() {
            userProfileRepository.save(UserProfileEntity.builder()
                    .userId(testUserId)
                    .selfStrength("문제 해결 능력")
                    .othersFeedback("침착하다")
                    .favoriteThing("코딩")
                    .aiFirstSentence("나는 문제를 해결하는 사람이다.")
                    .build());
            accuracyLogRepository.save(AccuracyLogEntity.builder()
                    .userId(testUserId).accuracyPercent(45)
                    .xpDelta(10.0).maeDelta(5.0)
                    .scoreBasis(com.example.metame_backend.domain.user.domain.ScoreBasis.BOTH).build());

            OnboardingResultResponse response = onboardingService.getOnboardingResult(testUserId);

            assertThat(response.accuracyPercent()).isEqualTo(45);
            assertThat(response.aiFirstSentence()).isEqualTo("나는 문제를 해결하는 사람이다.");
        }

        @Test
        @DisplayName("온보딩을 완료하지 않은 사용자 조회 시 ONBOARDING_NOT_FOUND 예외가 발생한다")
        void notFound_throwsException() {
            assertThatThrownBy(() -> onboardingService.getOnboardingResult(testUserId))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.ONBOARDING_NOT_FOUND));
        }
    }
}
