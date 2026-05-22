package com.example.metame_backend.domain.user.presentation.dto.base;

/**
 * API 스키마: NotificationSetting (User_Aggregate/Base)
 * 알림 설정 DTO — GET/PATCH 양방향 사용
 */
public record NotificationSettingDto(
        Boolean dailyQuestionEnabled,
        Boolean reportEnabled,
        Boolean marketingEnabled
) {
    public static NotificationSettingDto defaultSettings() {
        return new NotificationSettingDto(true, true, false);
    }
}
