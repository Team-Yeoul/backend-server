package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Builder
public class NotificationSettings {

    private final UUID settingId;
    private final UUID userId;
    private final boolean pushEnabled;
    private final LocalTime dailyQuestionTime;
    private final String timezone;
    private final boolean marketingConsent;
    private final LocalDateTime updatedAt;

    public static NotificationSettings defaultFor(UUID userId) {
        return NotificationSettings.builder()
                .userId(userId)
                .pushEnabled(true)
                .dailyQuestionTime(LocalTime.of(21, 0))
                .timezone("Asia/Seoul")
                .marketingConsent(false)
                .build();
    }

    public NotificationSettings update(boolean dailyQuestionEnabled, boolean reportEnabled, boolean marketingEnabled) {
        return NotificationSettings.builder()
                .settingId(settingId)
                .userId(userId)
                .pushEnabled(dailyQuestionEnabled || reportEnabled)
                .dailyQuestionTime(dailyQuestionTime)
                .timezone(timezone)
                .marketingConsent(marketingEnabled)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    public boolean isDailyQuestionEnabled() {
        return pushEnabled;
    }

    public boolean isReportEnabled() {
        return pushEnabled;
    }

    public boolean isMarketingEnabled() {
        return marketingConsent;
    }
}
