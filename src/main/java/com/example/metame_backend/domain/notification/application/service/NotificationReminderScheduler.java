package com.example.metame_backend.domain.notification.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

/**
 * 기록 리마인더. 사용자 설정 시각(daily_question_time)이 지난 뒤 10분 안에 한 번 알림을 남긴다.
 * 그날 기록이 이미 있으면 보내지 않는다. 10분마다 돌기 때문에 설정 시각마다 정확히 한 번 걸린다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationReminderScheduler {

    static final Duration WINDOW = Duration.ofMinutes(10);
    static final String TITLE = "오늘의 기록 시간이에요";
    static final String BODY = "오늘 기분과 생각을 한 줄이라도 남겨 보세요.";

    private final NotificationSettingsRepositoryPort notificationSettingsRepository;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final NotificationUseCase notificationUseCase;
    private final Clock clock;

    @Scheduled(cron = "0 */10 * * * *")
    public void sendRecordReminders() {
        int sent = sendRecordReminders(clock.instant());
        if (sent > 0) {
            log.info("Record reminders sent: count={}", sent);
        }
    }

    public int sendRecordReminders(Instant now) {
        int sent = 0;
        for (NotificationSettings settings : notificationSettingsRepository.findAllPushEnabled()) {
            try {
                if (sendIfDue(settings, now)) {
                    sent++;
                }
            } catch (RuntimeException e) {
                log.error("Record reminder failed: userId={}", settings.getUserId(), e);
            }
        }
        return sent;
    }

    boolean sendIfDue(NotificationSettings settings, Instant now) {
        ZonedDateTime local = now.atZone(ZoneId.of(settings.getTimezone()));
        long secondsSinceDue = Math.floorMod(
                Duration.between(settings.getDailyQuestionTime(), local.toLocalTime()).getSeconds(), 86_400L);
        if (secondsSinceDue >= WINDOW.getSeconds()) {
            return false;
        }
        UUID userId = settings.getUserId();
        // 마지막으로 지나간 설정 시각의 날짜를 쓴다. 자정을 넘긴 직후에는 전날의 설정 시각이 대상이다.
        LocalDate date = local.toLocalTime().isBefore(settings.getDailyQuestionTime())
                ? local.toLocalDate().minusDays(1)
                : local.toLocalDate();
        if (dailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, date)) {
            return false;
        }
        return notificationUseCase.recordOnce(userId, NotificationType.RECORD_REMINDER, TITLE, BODY, null,
                "REMINDER:" + date);
    }
}
