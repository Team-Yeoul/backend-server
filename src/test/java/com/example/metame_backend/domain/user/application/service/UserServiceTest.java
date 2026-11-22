package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserProfile;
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
import com.example.metame_backend.global.security.RedisKeyConstants;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService 단위 테스트")
class UserServiceTest {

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
    private User user;
    private UserProfile profile;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        userProfileRepository = new FakeUserProfileRepository();
        accuracyLogRepository = new FakeAccuracyLogRepository();
        nicknameRepository = new FakeNicknameRepository();
        notificationSettingsRepository = new FakeNotificationSettingsRepository();
        userService = new UserService(
                userRepository, userProfileRepository, accuracyLogRepository,
                notificationSettingsRepository, redisTemplate, jwtProvider,
                org.mockito.Mockito.mock(com.example.metame_backend.domain.user.application.port.in.ConsentUseCase.class));

        userId = UUID.randomUUID();
        user = User.builder()
                .userId(userId)
                .email("test@example.com")
                .passwordHash("hash")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(1995, 6, 1))
                .build();
        profile = UserProfile.builder()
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
            accuracyLogRepository.save(AccuracyLog.builder()
                    .userId(userId).accuracyPercent(java.math.BigDecimal.valueOf(45)).xpDelta(5.0).maeDelta(2.0)
                    .scoreBasis(ScoreBasis.RECORD_DEPTH).build());

            UserProfileResponse response = userService.getMyProfile(userId);

            assertThat(response.user().email()).isEqualTo("test@example.com");
            assertThat(response.profile().aiFirstSentence()).isEqualTo("나는 문제를 해결하는 사람이다.");
            assertThat(response.latestAccuracy().accuracyPercent()).isEqualTo(java.math.BigDecimal.valueOf(45));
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
        @DisplayName("이메일을 반환한다")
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
            userRepository.save(User.builder()
                    .userId(UUID.randomUUID()).email("taken@example.com")
                    .passwordHash("hash").role(UserRole.USER).build());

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
        @DisplayName("탈퇴 신청 시 계정 접근은 즉시 차단되지만, 관련 데이터는 보관 기간이 지나기 전까지 삭제되지 않는다")
        void success() {
            userRepository.save(user);
            userProfileRepository.save(profile);
            accuracyLogRepository.save(AccuracyLog.builder()
                    .userId(userId).accuracyPercent(java.math.BigDecimal.valueOf(45)).xpDelta(5.0).maeDelta(2.0)
                    .scoreBasis(ScoreBasis.RECORD_DEPTH).build());
            nicknameRepository.save(Nickname.builder()
                    .userId(userId).nicknameType(NicknameType.SELF)
                    .monsterId(UUID.randomUUID()).reason("이유").createdBy(userId).build());

            given(jwtProvider.getRemainingExpiration(anyString())).willReturn(3600000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            userService.deleteMyAccount(userId, "accessToken", false);

            assertThat(userRepository.existsById(userId)).isFalse();
            assertThat(userProfileRepository.existsByUserId(userId)).isTrue();
            assertThat(accuracyLogRepository.findTopByUserIdOrderByCreatedAtDesc(userId)).isPresent();
            assertThat(nicknameRepository.findByUserId(userId, org.springframework.data.domain.PageRequest.of(0, 10)).getContent()).isNotEmpty();
            verify(redisTemplate).delete(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId);
        }

        @Test
        @DisplayName("일반 삭제를 신청하면 120일이 지나야 완전 삭제 대상이 된다")
        void normalDelete_becomesDueForPurgeAfter120Days() {
            userRepository.save(user);
            given(jwtProvider.getRemainingExpiration(anyString())).willReturn(3600000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            userService.deleteMyAccount(userId, "accessToken", false);

            assertThat(userRepository.findAllDueForPurge(java.time.LocalDateTime.now().plusDays(119)))
                    .isEmpty();
            User withdrawn = userRepository.findAllDueForPurge(
                            java.time.LocalDateTime.now().plusDays(121))
                    .stream().filter(u -> u.getUserId().equals(userId)).findFirst().orElseThrow();
            assertThat(withdrawn.isDeleted()).isTrue();
        }

        @Test
        @DisplayName("빠른 삭제를 신청하면 30일이 지나면 완전 삭제 대상이 된다")
        void fastDelete_becomesDueForPurgeAfter30Days() {
            userRepository.save(user);
            given(jwtProvider.getRemainingExpiration(anyString())).willReturn(3600000L);
            given(redisTemplate.opsForValue()).willReturn(valueOperations);

            userService.deleteMyAccount(userId, "accessToken", true);

            assertThat(userRepository.findAllDueForPurge(java.time.LocalDateTime.now().plusDays(29)))
                    .isEmpty();
            User withdrawn = userRepository.findAllDueForPurge(
                            java.time.LocalDateTime.now().plusDays(31))
                    .stream().filter(u -> u.getUserId().equals(userId)).findFirst().orElseThrow();
            assertThat(withdrawn.isDeleted()).isTrue();
        }
    }

    @Nested
    @DisplayName("현재 정확도 조회")
    class GetMyAccuracy {

        @Test
        @DisplayName("정확도 로그가 있으면 최신 정확도를 반환한다")
        void withLog() {
            accuracyLogRepository.save(AccuracyLog.builder()
                    .userId(userId).accuracyPercent(java.math.BigDecimal.valueOf(60)).xpDelta(10.0).maeDelta(5.0)
                    .scoreBasis(ScoreBasis.BOTH).build());

            CurrentAccuracyResponse response = userService.getMyAccuracy(userId);

            assertThat(response.accuracyPercent()).isEqualTo(java.math.BigDecimal.valueOf(60));
        }

        @Test
        @DisplayName("정확도 로그가 없으면 0을 반환한다")
        void noLog_returnsZero() {
            CurrentAccuracyResponse response = userService.getMyAccuracy(userId);

            assertThat(response.accuracyPercent()).isEqualTo(java.math.BigDecimal.valueOf(0));
        }
    }

    @Nested
    @DisplayName("알림 설정 조회")
    class GetMyNotificationSettings {

        @Test
        @DisplayName("설정이 없으면 기본값을 반환한다")
        void noSettings_returnsDefault() {
            com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto response =
                    userService.getMyNotificationSettings(userId);

            assertThat(response.pushEnabled()).isTrue();
            assertThat(response.dailyQuestionTime()).isEqualTo(java.time.LocalTime.of(21, 0));
            assertThat(response.timezone()).isEqualTo("Asia/Seoul");
            assertThat(response.marketingConsent()).isFalse();
        }
    }

    @Nested
    @DisplayName("알림 설정 수정")
    class UpdateMyNotificationSettings {

        @Test
        @DisplayName("false 값도 그대로 저장되고 반환된다")
        void falseValues_arePersisted() {
            var request = new com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest(
                    false, java.time.LocalTime.of(9, 30), "UTC", false);

            var response = userService.updateMyNotificationSettings(userId, request);

            assertThat(response.pushEnabled()).isFalse();
            assertThat(response.dailyQuestionTime()).isEqualTo(java.time.LocalTime.of(9, 30));
            assertThat(response.timezone()).isEqualTo("UTC");
            assertThat(response.marketingConsent()).isFalse();

            var reloaded = userService.getMyNotificationSettings(userId);
            assertThat(reloaded.pushEnabled()).isFalse();
        }

        @Test
        @DisplayName("true였던 값을 false로 바꾸면 반영된다")
        void togglingToFalse_isReflected() {
            userService.updateMyNotificationSettings(userId,
                    new com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest(
                            true, java.time.LocalTime.of(21, 0), "Asia/Seoul", true));

            var response = userService.updateMyNotificationSettings(userId,
                    new com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest(
                            false, java.time.LocalTime.of(21, 0), "Asia/Seoul", false));

            assertThat(response.pushEnabled()).isFalse();
            assertThat(response.marketingConsent()).isFalse();
        }

        @Test
        @DisplayName("알림 설정만 바꾸면 오래된 약관 버전의 마케팅 동의를 현재 버전으로 갱신하지 않는다")
        void notificationOnlyUpdate_doesNotRenewStaleMarketingConsent() {
            var consentRepository = new com.example.metame_backend.domain.user.support.FakeConsentRepository();
            var consentService = new com.example.metame_backend.domain.user.application.service.ConsentService(
                    consentRepository, notificationSettingsRepository, userId -> { },
                    new com.example.metame_backend.domain.user.support.FakeSensitiveDeletionSchedulePort(),
                    new com.example.metame_backend.domain.user.support.FakeUserRepository());
            userService = new UserService(userRepository, userProfileRepository, accuracyLogRepository,
                    notificationSettingsRepository, redisTemplate, jwtProvider, consentService);
            notificationSettingsRepository.save(com.example.metame_backend.domain.user.domain.NotificationSettings.defaultFor(userId)
                    .update(true, java.time.LocalTime.of(21, 0), "Asia/Seoul", true));
            java.time.LocalDateTime oldChangedAt = java.time.LocalDateTime.of(2025, 1, 1, 0, 0);
            consentRepository.save(com.example.metame_backend.domain.user.domain.UserConsent.of(
                    userId, com.example.metame_backend.domain.user.domain.ConsentType.MARKETING, true, "2025.01.01", oldChangedAt));
            int historyBefore = consentRepository.history().size();

            userService.updateMyNotificationSettings(userId,
                    new com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest(
                            true, java.time.LocalTime.of(21, 0), "Asia/Seoul", true));

            assertThat(consentRepository.history()).hasSize(historyBefore);
            var stored = consentRepository.findByUserIdAndType(userId,
                    com.example.metame_backend.domain.user.domain.ConsentType.MARKETING).orElseThrow();
            assertThat(stored.getTermsVersion()).isEqualTo("2025.01.01");
            assertThat(stored.getChangedAt()).isEqualTo(oldChangedAt);
        }

        @Test
        @DisplayName("마케팅 동의를 새로 켜면 현재 약관 버전으로 동의가 기록된다")
        void turningMarketingOn_recordsCurrentVersion() {
            var consentRepository = new com.example.metame_backend.domain.user.support.FakeConsentRepository();
            var consentService = new com.example.metame_backend.domain.user.application.service.ConsentService(
                    consentRepository, notificationSettingsRepository, userId -> { },
                    new com.example.metame_backend.domain.user.support.FakeSensitiveDeletionSchedulePort(),
                    new com.example.metame_backend.domain.user.support.FakeUserRepository());
            userService = new UserService(userRepository, userProfileRepository, accuracyLogRepository,
                    notificationSettingsRepository, redisTemplate, jwtProvider, consentService);

            userService.updateMyNotificationSettings(userId,
                    new com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest(
                            true, java.time.LocalTime.of(21, 0), "Asia/Seoul", true));

            var stored = consentRepository.findByUserIdAndType(userId,
                    com.example.metame_backend.domain.user.domain.ConsentType.MARKETING).orElseThrow();
            assertThat(stored.isAgreed()).isTrue();
            assertThat(stored.getTermsVersion())
                    .isEqualTo(com.example.metame_backend.domain.user.presentation.dto.response.TermsResponse.CURRENT_VERSION);
        }
    }
}
