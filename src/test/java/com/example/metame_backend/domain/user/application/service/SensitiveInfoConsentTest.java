package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase.SensitiveInfoChange;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.SensitiveDeletionMode;
import com.example.metame_backend.domain.user.domain.SensitiveDeletionSchedule;
import com.example.metame_backend.domain.user.domain.UserConsent;
import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.response.ConsentsResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.TermsResponse;
import com.example.metame_backend.domain.user.support.FakeConsentRepository;
import com.example.metame_backend.domain.user.support.FakeNotificationSettingsRepository;
import com.example.metame_backend.domain.user.support.FakeSensitiveDeletionSchedulePort;
import com.example.metame_backend.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("민감정보 동의 변경과 예약 삭제")
class SensitiveInfoConsentTest {

    private final UUID userId = UUID.randomUUID();
    private final List<UUID> erasedUsers = new ArrayList<>();
    private FakeConsentRepository consentRepository;
    private FakeSensitiveDeletionSchedulePort schedulePort;
    private ConsentService consentService;

    @BeforeEach
    void setUp() {
        consentRepository = new FakeConsentRepository();
        schedulePort = new FakeSensitiveDeletionSchedulePort();
        consentService = new ConsentService(consentRepository, new FakeNotificationSettingsRepository(),
                erasedUsers::add, schedulePort, new com.example.metame_backend.domain.user.support.FakeUserRepository());
        // 가입 상태: 필수 동의 + 민감정보 동의
        consentService.recordSignupConsents(userId, List.of(
                new ConsentAgreement(ConsentType.SERVICE, true),
                new ConsentAgreement(ConsentType.PRIVACY, true),
                new ConsentAgreement(ConsentType.SENSITIVE, true)));
    }

    private static SensitiveInfoChange withdraw(SensitiveDeletionMode mode, boolean delayedConsent) {
        return new SensitiveInfoChange(false, TermsResponse.CURRENT_VERSION, mode, delayedConsent);
    }

    private static SensitiveInfoChange agree() {
        return new SensitiveInfoChange(true, TermsResponse.CURRENT_VERSION, null, false);
    }

    @Test
    @DisplayName("즉시 삭제로 철회하면 바로 파기하고 예약은 만들지 않는다")
    void immediateWithdrawErasesNow() {
        ConsentsResponse response = consentService.updateSensitiveInfo(userId, withdraw(SensitiveDeletionMode.IMMEDIATE, false));

        assertThat(erasedUsers).containsExactly(userId);
        assertThat(schedulePort.findByUserId(userId)).isEmpty();
        assertThat(response.sensitiveInfo().agreed()).isFalse();
        assertThat(response.sensitiveInfo().deletionScheduledAt()).isNull();
    }

    @Test
    @DisplayName("1개월 보관으로 철회하면 보관 동의를 기록하고 1개월 뒤 파기를 예약한다. 이때는 파기하지 않는다")
    void delayedWithdrawSchedulesErasureOneMonthLater() {
        LocalDateTime before = LocalDateTime.now();
        ConsentsResponse response = consentService.updateSensitiveInfo(userId,
                withdraw(SensitiveDeletionMode.DELAYED, true));

        assertThat(erasedUsers).isEmpty();
        SensitiveDeletionSchedule schedule = schedulePort.findByUserId(userId).orElseThrow();
        assertThat(schedule.executeAt()).isAfterOrEqualTo(before.plusMonths(1));
        assertThat(schedule.executeAt()).isBefore(LocalDateTime.now().plusMonths(1).plusSeconds(1));
        assertThat(response.sensitiveInfo().agreed()).isFalse();
        assertThat(response.sensitiveInfo().deletionScheduledAt()).isEqualTo(schedule.executeAt());
        assertThat(consentRepository.findByUserIdAndType(userId, ConsentType.DELAYED_DELETION))
                .hasValueSatisfying(c -> assertThat(c.isAgreed()).isTrue());
    }

    @Test
    @DisplayName("1개월 보관을 고르고 보관 동의를 보내지 않으면 거부하고 아무것도 바꾸지 않는다")
    void delayedWithoutRetentionConsentIsRejected() {
        int historyBefore = consentRepository.history().size();

        assertThatThrownBy(() -> consentService.updateSensitiveInfo(userId, withdraw(SensitiveDeletionMode.DELAYED, false)))
                .isInstanceOf(BusinessException.class);

        assertThat(consentRepository.history()).hasSize(historyBefore);
        assertThat(schedulePort.findByUserId(userId)).isEmpty();
        assertThat(consentRepository.findByUserIdAndType(userId, ConsentType.SENSITIVE))
                .hasValueSatisfying(c -> assertThat(c.isAgreed()).isTrue());
    }

    @Test
    @DisplayName("철회인데 삭제 방식을 보내지 않으면 거부한다")
    void withdrawWithoutModeIsRejected() {
        assertThatThrownBy(() -> consentService.updateSensitiveInfo(userId, withdraw(null, false)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("약관 버전이 현재 버전과 다르면 거부한다")
    void staleTermsVersionIsRejected() {
        assertThatThrownBy(() -> consentService.updateSensitiveInfo(userId,
                new SensitiveInfoChange(true, "2020.01.01", null, false)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("예약 시각이 지나면 파기하고 예약과 보관 동의를 지운다. 지나기 전에는 건드리지 않는다")
    void dueScheduleIsExecutedOnlyAfterTime() {
        consentService.updateSensitiveInfo(userId, withdraw(SensitiveDeletionMode.DELAYED, true));
        LocalDateTime executeAt = schedulePort.findByUserId(userId).orElseThrow().executeAt();

        assertThat(consentService.executeDueSensitiveDeletion(userId, executeAt.minusDays(1))).isFalse();
        assertThat(erasedUsers).isEmpty();

        assertThat(consentService.executeDueSensitiveDeletion(userId, executeAt)).isTrue();
        assertThat(erasedUsers).containsExactly(userId);
        assertThat(schedulePort.findByUserId(userId)).isEmpty();
        assertThat(consentRepository.findByUserIdAndType(userId, ConsentType.DELAYED_DELETION))
                .hasValueSatisfying(c -> assertThat(c.isAgreed()).isFalse());
    }

    @Test
    @DisplayName("보관 기간 안에 다시 동의하면 예약을 취소하고 데이터는 파기하지 않는다")
    void agreeingAgainCancelsScheduledErasure() {
        consentService.updateSensitiveInfo(userId, withdraw(SensitiveDeletionMode.DELAYED, true));

        ConsentsResponse response = consentService.updateSensitiveInfo(userId, agree());

        assertThat(schedulePort.findByUserId(userId)).isEmpty();
        assertThat(erasedUsers).isEmpty();
        assertThat(response.sensitiveInfo().agreed()).isTrue();
        assertThat(response.sensitiveInfo().deletionScheduledAt()).isNull();
    }

    @Test
    @DisplayName("일반 동의 변경 API로는 민감정보 동의를 바꿀 수 없다")
    void generalUpdateCannotChangeSensitiveConsent() {
        assertThatThrownBy(() -> consentService.updateMyConsents(userId,
                List.of(new ConsentAgreement(ConsentType.SENSITIVE, false))))
                .isInstanceOf(BusinessException.class);
        assertThat(erasedUsers).isEmpty();
    }

    @Test
    @DisplayName("파기 실행 직전에 다시 동의했다면 파기하지 않고 예약만 지운다")
    void reAgreementBeforeExecutionPreventsErasure() {
        consentService.updateSensitiveInfo(userId, withdraw(SensitiveDeletionMode.DELAYED, true));
        LocalDateTime executeAt = schedulePort.findByUserId(userId).orElseThrow().executeAt();
        // 재동의가 먼저 저장된 상황(취소 전 경쟁)을 흉내 낸다
        consentRepository.save(UserConsent.of(userId, ConsentType.SENSITIVE, true,
                TermsResponse.CURRENT_VERSION, executeAt.minusDays(2)));

        assertThat(consentService.executeDueSensitiveDeletion(userId, executeAt)).isFalse();
        assertThat(erasedUsers).isEmpty();
        assertThat(schedulePort.findByUserId(userId)).isEmpty();
    }

    @Test
    @DisplayName("다시 하기 등으로 같은 보관 예약을 반복해도 처음 예약 시각을 유지한다")
    void repeatedDelayedWithdrawKeepsFirstSchedule() {
        consentService.updateSensitiveInfo(userId, withdraw(SensitiveDeletionMode.DELAYED, true));
        LocalDateTime first = schedulePort.findByUserId(userId).orElseThrow().executeAt();

        consentService.updateSensitiveInfo(userId, withdraw(SensitiveDeletionMode.DELAYED, true));

        assertThat(schedulePort.findByUserId(userId).orElseThrow().executeAt()).isEqualTo(first);
    }
}
