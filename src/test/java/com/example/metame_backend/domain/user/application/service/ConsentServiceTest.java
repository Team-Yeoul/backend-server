package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase.SensitiveInfoChange;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.SensitiveDeletionMode;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.response.ConsentsResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.TermsResponse;
import com.example.metame_backend.domain.user.support.FakeConsentRepository;
import com.example.metame_backend.domain.user.support.FakeNotificationSettingsRepository;
import com.example.metame_backend.domain.user.support.FakeSensitiveDeletionSchedulePort;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ConsentService 단위 테스트")
class ConsentServiceTest {

    private final UUID userId = UUID.randomUUID();
    private FakeConsentRepository consentRepository;
    private FakeNotificationSettingsRepository notificationSettingsRepository;
    private ConsentService consentService;

    @BeforeEach
    void setUp() {
        consentRepository = new FakeConsentRepository();
        notificationSettingsRepository = new FakeNotificationSettingsRepository();
        consentService = new ConsentService(consentRepository, notificationSettingsRepository, erasedUsers::add,
                new FakeSensitiveDeletionSchedulePort(),
                new com.example.metame_backend.domain.user.support.FakeUserRepository());
    }

    // 파기 호출 기록 (민감정보 파기 포트의 테스트 대역)
    private final List<UUID> erasedUsers = new java.util.ArrayList<>();

    private static ConsentAgreement agree(ConsentType type, boolean agreed) {
        return new ConsentAgreement(type, agreed);
    }

    private static List<ConsentAgreement> requiredAgreements() {
        return List.of(agree(ConsentType.SERVICE, true), agree(ConsentType.PRIVACY, true));
    }

    @Nested
    @DisplayName("조회")
    class Get {

        @Test
        @DisplayName("기록이 없으면 모든 동의 종류를 미동의로 돌려준다")
        void returnsAllTypesAsNotAgreed() {
            ConsentsResponse response = consentService.getMyConsents(userId);

            assertThat(response.termsVersion()).isEqualTo(TermsResponse.CURRENT_VERSION);
            assertThat(response.consents()).hasSize(ConsentType.values().length);
            assertThat(response.consents()).allSatisfy(item -> {
                assertThat(item.agreed()).isFalse();
                assertThat(item.changedAt()).isNull();
            });
        }
    }

    @Nested
    @DisplayName("가입 시 동의 기록")
    class Signup {

        @Test
        @DisplayName("필수 동의가 모두 있으면 보낸 항목을 기록한다")
        void recordsSubmittedConsents() {
            consentService.recordSignupConsents(userId, List.of(
                    agree(ConsentType.SERVICE, true),
                    agree(ConsentType.PRIVACY, true),
                    agree(ConsentType.SENSITIVE, true)));

            assertThat(consentService.getMyConsents(userId).consents())
                    .filteredOn(item -> item.consentType() == ConsentType.SENSITIVE)
                    .singleElement()
                    .satisfies(item -> assertThat(item.agreed()).isTrue());
        }

        @Test
        @DisplayName("PRIVACY가 빠지면 CONSENT_REQUIRED로 거부한다")
        void rejectsMissingRequiredConsent() {
            assertThatThrownBy(() -> consentService.recordSignupConsents(userId,
                    List.of(agree(ConsentType.SERVICE, true), agree(ConsentType.SENSITIVE, true))))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CONSENT_REQUIRED));
            assertThat(consentRepository.history()).isEmpty();
        }
    }

    @Nested
    @DisplayName("동의 변경")
    class Update {

        @Test
        @DisplayName("필수 동의는 철회할 수 없고, 아무것도 저장되지 않는다")
        void rejectsWithdrawalOfRequiredConsent() {
            consentService.recordSignupConsents(userId, requiredAgreements());
            int before = consentRepository.history().size();

            assertThatThrownBy(() -> consentService.updateMyConsents(userId, List.of(
                    agree(ConsentType.MARKETING, true),
                    agree(ConsentType.SERVICE, false))))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CONSENT_WITHDRAW_NOT_ALLOWED));
            assertThat(consentRepository.history()).hasSize(before);
        }

        @Test
        @DisplayName("같은 종류를 두 번 보내면 거부한다")
        void rejectsDuplicateType() {
            assertThatThrownBy(() -> consentService.updateMyConsents(userId, List.of(
                    agree(ConsentType.SENSITIVE, true),
                    agree(ConsentType.SENSITIVE, false))))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("민감정보 동의를 철회하면 민감정보 처리 게이트가 막는다")
        void withdrawingSensitiveConsentBlocksSensitiveProcessing() {
            consentService.recordSignupConsents(userId, List.of(
                    agree(ConsentType.SERVICE, true),
                    agree(ConsentType.PRIVACY, true),
                    agree(ConsentType.SENSITIVE, true)));
            consentService.requireSensitiveConsent(userId);

            consentService.updateSensitiveInfo(userId, new SensitiveInfoChange(
                    false, TermsResponse.CURRENT_VERSION, SensitiveDeletionMode.IMMEDIATE, false));

            assertThatThrownBy(() -> consentService.requireSensitiveConsent(userId))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SENSITIVE_CONSENT_REQUIRED));
        }

        @Test
        @DisplayName("동의하지 않은 사용자는 민감정보 처리가 거부된다")
        void requireSensitiveConsentRejectsWhenNeverAgreed() {
            assertThatThrownBy(() -> consentService.requireSensitiveConsent(userId))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SENSITIVE_CONSENT_REQUIRED));
        }

        @Test
        @DisplayName("같은 값을 다시 보내면 이력을 추가하지 않는다")
        void unchangedValueDoesNotAppendHistory() {
            consentService.updateMyConsents(userId, List.of(agree(ConsentType.MARKETING, true)));
            int before = consentRepository.history().size();

            consentService.updateMyConsents(userId, List.of(agree(ConsentType.MARKETING, true)));

            assertThat(consentRepository.history()).hasSize(before);
        }

        @Test
        @DisplayName("마케팅 동의는 알림 설정의 marketing 값과 함께 바뀐다")
        void marketingConsentSyncsNotificationSettings() {
            consentService.updateMyConsents(userId, List.of(agree(ConsentType.MARKETING, true)));

            NotificationSettings settings = notificationSettingsRepository.findByUserId(userId).orElseThrow();
            assertThat(settings.isMarketingConsent()).isTrue();
        }
    }

    @Nested
    @DisplayName("민감정보 동의 철회와 보관 기간")
    class SensitiveWithdrawalAndRetention {

        @Test
        @DisplayName("민감정보 동의를 철회하면 기록·AI 데이터를 즉시 파기한다")
        void withdrawingSensitiveErasesImmediately() {
            UUID userId = UUID.randomUUID();
            consentService.recordSignupConsents(userId, List.of(
                    agree(ConsentType.SERVICE, true), agree(ConsentType.PRIVACY, true),
                    agree(ConsentType.SENSITIVE, true)));
            erasedUsers.clear();

            consentService.updateSensitiveInfo(userId, new SensitiveInfoChange(
                    false, TermsResponse.CURRENT_VERSION, SensitiveDeletionMode.IMMEDIATE, false));

            assertThat(erasedUsers).containsExactly(userId);
        }

        @Test
        @DisplayName("민감정보 동의를 하거나 다른 동의만 바꾸면 파기하지 않는다")
        void agreeingOrOtherChangesDoNotErase() {
            UUID userId = UUID.randomUUID();
            consentService.recordSignupConsents(userId, requiredAgreements());
            erasedUsers.clear();

            consentService.updateSensitiveInfo(userId, new SensitiveInfoChange(
                    true, TermsResponse.CURRENT_VERSION, null, false));
            consentService.updateMyConsents(userId, List.of(agree(ConsentType.MARKETING, false)));

            assertThat(erasedUsers).isEmpty();
        }

        @Test
        @DisplayName("철회 이력 정리는 현재 시각에서 3년 전을 기준으로 한다")
        void purgeUsesThreeYearCutoff() {
            java.time.LocalDateTime now = java.time.LocalDateTime.of(2026, 11, 22, 4, 30);

            consentService.purgeExpiredWithdrawals(now);

            assertThat(consentRepository.purgedBefore()).isEqualTo(now.minusYears(3));
        }
    }
}
