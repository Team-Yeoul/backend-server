package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalTime;

/**
 * API 스키마: NotificationSetting (User_Aggregate/Base)
 * 알림 설정 DTO — GET/PATCH 양방향 사용
 */
public record NotificationSettingDto(
        Boolean pushEnabled,
        @JsonFormat(pattern = "HH:mm") LocalTime dailyQuestionTime,
        String timezone,
        Boolean marketingConsent
) {
    public static NotificationSettingDto from(NotificationSettings settings) {
        return new NotificationSettingDto(
                settings.isPushEnabled(),
                settings.getDailyQuestionTime(),
                settings.getTimezone(),
                settings.isMarketingConsent()
        );
    }
}
