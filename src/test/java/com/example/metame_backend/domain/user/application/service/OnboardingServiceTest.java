package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("OnboardingService 단위 테스트")
class OnboardingServiceTest {

    @InjectMocks
    private OnboardingService onboardingService;

    @Mock
    private UserRepositoryPort userRepository;

    @Mock
    private UserProfileRepositoryPort userProfileRepository;

    @Mock
    private AccuracyLogRepositoryPort accuracyLogRepository;

    @Mock
    private AIGenerationPort aiGenerationPort;

    private UUID testUserId;
    private OnboardingRequest testRequest;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testRequest = new OnboardingRequest(
                "나는 성장하는 사람이다",
                "문제 해결 능력",
                "침착하다",
                "코딩"
        );
    }

    @Nested
    @DisplayName("온보딩 제출 테스트")
    class SubmitOnboardingTest {

        @Test
        @DisplayName("정상적인 온보딩 제출 시 프로필과 정확도 로그가 생성된다")
        void submitOnboarding_Success() {
            // given
            String aiFirstSentence = "나는 문제 해결을 즐기며 코딩을 통해 성장하는 사람이다.";

            given(userRepository.existsById(testUserId)).willReturn(true);
            given(userProfileRepository.existsByUserId(testUserId)).willReturn(false);
            given(aiGenerationPort.generateFirstSentence(
                    testRequest.selfStrength(),
                    testRequest.othersFeedback(),
                    testRequest.favoriteThing()
            )).willReturn(aiFirstSentence);
            given(userProfileRepository.save(any(UserProfileEntity.class)))
                    .willAnswer(invocation -> invocation.getArgument(0));
            given(accuracyLogRepository.save(any(AccuracyLogEntity.class)))
                    .willAnswer(invocation -> invocation.getArgument(0));

            // when
            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            // then
            assertThat(response).isNotNull();
            assertThat(response.accuracyPercent()).isEqualTo(12);
            assertThat(response.aiFirstSentence()).isEqualTo(aiFirstSentence);

            // 프로필 저장 검증
            ArgumentCaptor<UserProfileEntity> profileCaptor = ArgumentCaptor.forClass(UserProfileEntity.class);
            verify(userProfileRepository).save(profileCaptor.capture());
            UserProfileEntity savedProfile = profileCaptor.getValue();
            assertThat(savedProfile.getUserId()).isEqualTo(testUserId);
            assertThat(savedProfile.getSelfStrength()).isEqualTo(testRequest.selfStrength());
            assertThat(savedProfile.getUserFirstSentence()).isEqualTo(testRequest.myOneSentence());

            // 정확도 로그 저장 검증
            ArgumentCaptor<AccuracyLogEntity> logCaptor = ArgumentCaptor.forClass(AccuracyLogEntity.class);
            verify(accuracyLogRepository).save(logCaptor.capture());
            AccuracyLogEntity savedLog = logCaptor.getValue();
            assertThat(savedLog.getUserId()).isEqualTo(testUserId);
            assertThat(savedLog.getAccuracyPercent()).isEqualTo(12);
            assertThat(savedLog.getScoreBasis()).isEqualTo(ScoreBasis.RECORD_DEPTH);
        }

        @Test
        @DisplayName("존재하지 않는 사용자의 온보딩 제출 시 예외가 발생한다")
        void submitOnboarding_UserNotFound_ThrowsException() {
            // given
            given(userRepository.existsById(testUserId)).willReturn(false);

            // when & then
            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, testRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND);
                    });
        }

        @Test
        @DisplayName("이미 온보딩을 완료한 사용자가 다시 제출 시 예외가 발생한다")
        void submitOnboarding_AlreadySubmitted_ThrowsException() {
            // given
            given(userRepository.existsById(testUserId)).willReturn(true);
            given(userProfileRepository.existsByUserId(testUserId)).willReturn(true);

            // when & then
            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, testRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getErrorCode()).isEqualTo(ErrorCode.ONBOARDING_ALREADY_SUBMITTED);
                    });
        }
    }

    @Nested
    @DisplayName("온보딩 결과 조회 테스트")
    class GetOnboardingResultTest {

        @Test
        @DisplayName("온보딩 결과 조회 시 프로필과 최신 정확도를 반환한다")
        void getOnboardingResult_Success() {
            // given
            UserProfileEntity profile = UserProfileEntity.builder()
                    .profileId(UUID.randomUUID())
                    .userId(testUserId)
                    .selfStrength("문제 해결 능력")
                    .othersFeedback("침착하다")
                    .favoriteThing("코딩")
                    .aiFirstSentence("나는 문제를 해결하는 사람이다.")
                    .build();

            AccuracyLogEntity latestLog = AccuracyLogEntity.builder()
                    .logId(UUID.randomUUID())
                    .userId(testUserId)
                    .accuracyPercent(45)
                    .xpDelta(10.0)
                    .maeDelta(5.0)
                    .scoreBasis(ScoreBasis.BOTH)
                    .build();

            given(userProfileRepository.findByUserId(testUserId)).willReturn(Optional.of(profile));
            given(accuracyLogRepository.findTopByUserIdOrderByCreatedAtDesc(testUserId))
                    .willReturn(Optional.of(latestLog));

            // when
            OnboardingResultResponse response = onboardingService.getOnboardingResult(testUserId);

            // then
            assertThat(response.accuracyPercent()).isEqualTo(45);
            assertThat(response.aiFirstSentence()).isEqualTo("나는 문제를 해결하는 사람이다.");
        }

        @Test
        @DisplayName("온보딩을 완료하지 않은 사용자 조회 시 예외가 발생한다")
        void getOnboardingResult_NotFound_ThrowsException() {
            // given
            given(userProfileRepository.findByUserId(testUserId)).willReturn(Optional.empty());

            // when & then
            assertThatThrownBy(() -> onboardingService.getOnboardingResult(testUserId))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> {
                        BusinessException be = (BusinessException) ex;
                        assertThat(be.getErrorCode()).isEqualTo(ErrorCode.ONBOARDING_NOT_FOUND);
                    });
        }
    }
}
