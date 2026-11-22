package com.example.metame_backend.domain.notification.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.notification.support.FakeNotificationUseCase;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.support.FakeNotificationSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("기록 리마인더 스케줄러")
class NotificationReminderSchedulerTest {

    private final UUID userId = UUID.randomUUID();
    private FakeNotificationSettingsRepository settingsRepository;
    private DailyRecordRepositoryPort dailyRecordRepository;
    private FakeNotificationUseCase notificationUseCase;
    private NotificationReminderScheduler scheduler;

    @BeforeEach
    void setUp() {
        settingsRepository = new FakeNotificationSettingsRepository();
        dailyRecordRepository = mock(DailyRecordRepositoryPort.class);
        notificationUseCase = new FakeNotificationUseCase();
        scheduler = new NotificationReminderScheduler(settingsRepository, dailyRecordRepository, notificationUseCase,
                Clock.systemUTC());
        settingsRepository.save(NotificationSettings.defaultFor(userId)
                .update(true, LocalTime.of(21, 0), "Asia/Seoul", false));
    }

    // 2026-11-22 21:00 KST = 12:00 UTC
    private static Instant kst(int hour, int minute) {
        return kstAt(LocalDate.of(2026, 11, 22), hour, minute);
    }

    private static Instant kstAt(LocalDate date, int hour, int minute) {
        return ZonedDateTime.of(date, LocalTime.of(hour, minute), ZoneId.of("Asia/Seoul")).toInstant();
    }

    @Test
    @DisplayName("설정 시각 직후 10분 안에 한 번만 보낸다. 같은 날 다시 돌아도 알림을 더 만들지 않는다")
    void sendsOnceInsideWindow() {
        assertThat(scheduler.sendRecordReminders(kst(21, 4))).isEqualTo(1);
        assertThat(scheduler.sendRecordReminders(kst(21, 8))).isZero();
        assertThat(notificationUseCase.recorded()).hasSize(1);
        assertThat(notificationUseCase.recorded()).allSatisfy(r -> {
            assertThat(r.type()).isEqualTo(NotificationType.RECORD_REMINDER);
            assertThat(r.userId()).isEqualTo(userId);
        });
    }

    @Test
    @DisplayName("설정 시각 전이나 10분이 지나면 보내지 않는다")
    void doesNotSendOutsideWindow() {
        assertThat(scheduler.sendRecordReminders(kst(20, 59))).isZero();
        assertThat(scheduler.sendRecordReminders(kst(21, 10))).isZero();
    }

    @Test
    @DisplayName("그날 기록이 이미 있으면 보내지 않는다")
    void skipsWhenAlreadyRecordedToday() {
        when(dailyRecordRepository.existsByUserIdAndCreatedAtDate(eq(userId), any())).thenReturn(true);

        assertThat(scheduler.sendRecordReminders(kst(21, 3))).isZero();
        assertThat(notificationUseCase.recorded()).isEmpty();
    }

    @Test
    @DisplayName("푸시가 꺼진 사용자는 대상이 아니다")
    void skipsPushDisabled() {
        settingsRepository.save(NotificationSettings.defaultFor(userId)
                .update(false, LocalTime.of(21, 0), "Asia/Seoul", false));

        assertThat(scheduler.sendRecordReminders(kst(21, 3))).isZero();
    }

    @Test
    @DisplayName("자정을 넘긴 직후에는 전날의 설정 시각을 기준으로 기록 여부를 본다")
    void midnightCrossingUsesDueDay() {
        settingsRepository.save(NotificationSettings.defaultFor(userId)
                .update(true, LocalTime.of(23, 55), "Asia/Seoul", false));
        when(dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, LocalDate.of(2026, 11, 22)))
                .thenReturn(true);

        // 11-23 00:03은 11-22 23:55 설정의 직후다. 11-22 기록이 있으므로 보내지 않는다.
        assertThat(scheduler.sendRecordReminders(kstAt(LocalDate.of(2026, 11, 23), 0, 3))).isZero();
        assertThat(notificationUseCase.recorded()).isEmpty();
    }

    @Test
    @DisplayName("자정 직후 전날 기록이 없으면 전날 설정 시각의 리마인더로 한 번 보낸다")
    void midnightCrossingSendsForDueDay() {
        settingsRepository.save(NotificationSettings.defaultFor(userId)
                .update(true, LocalTime.of(23, 55), "Asia/Seoul", false));

        assertThat(scheduler.sendRecordReminders(kstAt(LocalDate.of(2026, 11, 23), 0, 3))).isEqualTo(1);
        assertThat(scheduler.sendRecordReminders(kstAt(LocalDate.of(2026, 11, 23), 0, 6))).isZero();
        assertThat(notificationUseCase.recorded()).hasSize(1);
    }
}
