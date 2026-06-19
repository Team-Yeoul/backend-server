package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.domain.SubscriptionTier;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateAccountRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.AccountResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.CurrentAccuracyResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.UserProfileResponse;
import com.example.metame_backend.domain.user.support.FakeAccuracyLogRepository;
import com.example.metame_backend.domain.user.support.FakeNicknameRepository;
import com.example.metame_backend.domain.user.support.FakeNotificationSettingsRepository;
import com.example.metame_backend.domain.user.support.FakeUserProfileRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService 단위 테스트")
class UserServiceTest {

    // 외부 경계(Redis, JWT)만 mock
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private JwtProvider jwtProvider;
    @Mock private ValueOperations<String, String> valueOperations;

    private FakeUserRepository userRepository;
    private FakeUserProfileRepository userProfileRepository;
    private FakeAccuracyLogRepository accuracyLogRepository;
    private FakeNicknameRepository nicknameRepository;
    private FakeNotificationSettingsRepository notificationSettingsRepository;
    private UserService userService;

    private UUID userId;
    private UserEntity user;
    private UserProfileEntity profile;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        userProfileRepository = new FakeUserProfileRepository();
        accuracyLogRepository = new FakeAccuracyLogRepository();
        nicknameRepository = new FakeNicknameRepository();
        notificationSettingsRepository = new FakeNotificationSettingsRepository();
        userService = new UserService(
                userRepository, userProfileRepository, accuracyLogRepository,
                nicknameRepository, notificationSettingsRepository, redisTemplate, jwtProvider);

        userId = UUID.randomUUID();
        user = UserEntity.builder()
                .userId(userId)
                .email("test@example.com")
                .passwordHash("hash")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(1995, 6, 1))
                .subscriptionTier(SubscriptionTier.FREE)
                .build();
        profile = UserProfileEntity.builder()
                .userId(userId)
                .selfStrength("문제해결력")
                .othersFeedback("침착하다")
                .favoriteThing("코딩")
                .aiFirstSentence("나는 문제를 해결하는 사람이다.")
                .build();
    }

    @Nested
    @DisplayName("내 프로필 조회")
    class GetMyProfile {

        @Test
        @DisplayName("정확도 로그가 있으면 최신 정확도와 함께 반환한다")
        void withAccuracyLog() {
            userRepository.save(user);
            userProfileRepository.save(profile);
            accuracyLogRepository.save(AccuracyLogEntity.builder()
                    .userId(userId).accuracyPercent(45).xpDelta(5.0).maeDelta(2.0)
                    .scoreBasis(ScoreBasis.RECORD_DEPTH).build());

            UserProfileResponse response = userService.getMyProfile(userId);

            assertThat(response.user().email()).isEqualTo("test@example.com");
            assertThat(response.profile().aiFirstSentence()).isEqualTo("나는 문제를 해결하는 사람이다.");
            assertThat(response.latestAccuracy().accuracyPercent()).isEqualTo(45);
        }

        @Test
        @DisplayName("온보딩을 안 한 사용자는 ONBOARDING_NOT_FOUND 예외가 발생한다")
        void onboardingNotDone_throwsException() {
            userRepository.save(user);

            assertThatThrownBy(() -> userService.getMyProfile(userId))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.ONBOARDING_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("계정 정보 조회")
    class GetMyAccount {

        @Test
        @DisplayName("이메일과 구독 정보를 반환한다")
        void success() {
            userRepository.save(user);

            AccountResponse response = userService.getMyAccount(userId);

            assertThat(response.user().email()).isEqualTo("test@example.com");
        }

        @Test
        @DisplayName("존재하지 않는 유저면 USER_NOT_FOUND 예외가 발생한다")
        void userNotFound_throwsException() {
            assertThatThrownBy(() -> userService.getMyAccount(userId))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.USER_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("계정 정보 수정")
    class UpdateMyAccount {

        @Test
        @DisplayName("사용 가능한 이메일로 변경하면 변경된 이메일을 반환한다")
        void success() {
            userRepository.save(user);

            AccountResponse response = userService.updateMyAccount(userId, new UpdateAccountRequest("new@example.com"));

            assertThat(response.user().email()).isEqualTo("new@example.com");
        }

        @Test
        @DisplayName("현재 이메일과 동일한 이메일로 변경하면 중복 체크 없이 성공한다")
        void sameEmail_success() {
            userRepository.save(user);

            AccountResponse response = userService.updateMyAccount(userId, new UpdateAccountRequest("test@example.com"));

            assertThat(response.user().email()).isEqualTo("test@example.com");
        }

        @Test
        @DisplayName("타인이 사용 중인 이메일로 변경하면 AUTH_EMAIL_ALREADY_EXISTS 예외가 발생한다")
        void duplicateEmail_throwsException() {
            userRepository.save(user);
            userRepository.save(UserEntity.builder()
                    .userId(UUID.randomUUID()).email("taken@example.com")
                    .passwordHash("hash").role(UserRole.USER)
                    .subscriptionTier(SubscriptionTier.FREE).build());

            assertThatThrownBy(() -> userService.updateMyAccount(userId, new UpdateAccountRequest("taken@example.com")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS));
        }
    }

    @Nested
    @DisplayName("회원 탈퇴")
    class DeleteMyAccount {

        @Test
        @DisplayName("탈퇴 후 사용자와 모든 관련 데이터가 삭제된다")
        void success() {
            userRepository.save(user);
            userProfileRepository.save(profile);
            accuracyLogRepository.save(AccuracyLogEntity.builder()
                    .userId(userId).accuracyPercent(45).xpDelta(5.0).maeDelta(2.0)
                    .scoreBasis(ScoreBasis.RECORD_DEPTH).build());
            nicknameRepository.save(NicknameEntity.builder()
                    .userId(userId).nicknameType(NicknameType.SELF)
                    .nickname("탐구자").reason("이유").createdBy(userId).build());
            notificationSettingsRepository.save(UserNotificationSettingsEntity.defaultFor(userId));

            given(jwtProvider.getRemainingExpiration(anyString())).willReturn(3600000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            userService.deleteMyAccount(userId, "accessToken");

            assertThat(userRepository.existsById(userId)).isFalse();
            assertThat(userProfileRepository.existsByUserId(userId)).isFalse();
            assertThat(accuracyLogRepository.findTopByUserIdOrderByCreatedAtDesc(userId)).isEmpty();
            assertThat(nicknameRepository.findByUserId(userId, org.springframework.data.domain.PageRequest.of(0, 10)).getContent()).isEmpty();
            assertThat(notificationSettingsRepository.findById(userId)).isEmpty();
            verify(redisTemplate).delete("RT:" + userId);
        }
    }

    @Nested
    @DisplayName("현재 정확도 조회")
    class GetMyAccuracy {

        @Test
        @DisplayName("정확도 로그가 있으면 최신 정확도를 반환한다")
        void withLog() {
            accuracyLogRepository.save(AccuracyLogEntity.builder()
                    .userId(userId).accuracyPercent(60).xpDelta(10.0).maeDelta(5.0)
                    .scoreBasis(ScoreBasis.BOTH).build());

            CurrentAccuracyResponse response = userService.getMyAccuracy(userId);

            assertThat(response.accuracyPercent()).isEqualTo(60);
        }

        @Test
        @DisplayName("정확도 로그가 없으면 0을 반환한다")
        void noLog_returnsZero() {
            CurrentAccuracyResponse response = userService.getMyAccuracy(userId);

            assertThat(response.accuracyPercent()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("알림 설정 조회 및 수정")
    class NotificationSettings {

        @Test
        @DisplayName("알림 설정이 없으면 기본값을 반환한다")
        void getSettings_noRecord_returnsDefault() {
            userRepository.save(user);

            NotificationSettingDto result = userService.getNotificationSettings(userId);

            assertThat(result.dailyQuestionEnabled()).isTrue();
            assertThat(result.reportEnabled()).isTrue();
            assertThat(result.marketingEnabled()).isFalse();
        }

        @Test
        @DisplayName("알림 설정을 수정하면 변경된 값이 반환된다")
        void updateSettings_success() {
            userRepository.save(user);
            notificationSettingsRepository.save(UserNotificationSettingsEntity.defaultFor(userId));

            NotificationSettingDto result = userService.updateNotificationSettings(
                    userId, new NotificationSettingDto(false, true, true));

            assertThat(result.dailyQuestionEnabled()).isFalse();
            assertThat(result.marketingEnabled()).isTrue();
        }
    }
}
