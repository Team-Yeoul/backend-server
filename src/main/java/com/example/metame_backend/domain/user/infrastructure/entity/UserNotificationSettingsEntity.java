package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.NotificationSettings;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * ERD USER_SETTINGS 매핑.
 * 기존 NotificationSettings 포트와의 호환을 위해 클래스명은 유지한다.
 */
@Entity
@Table(name = "user_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserNotificationSettingsEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "setting_id", updatable = false, nullable = false)
    private UUID settingId;

    @Column(name = "user_id", updatable = false, nullable = false, unique = true)
    private UUID userId;

    @Column(name = "push_enabled", nullable = false)
    @Builder.Default
    private boolean pushEnabled = true;

    @Column(name = "daily_question_time", nullable = false)
    @Builder.Default
    private LocalTime dailyQuestionTime = LocalTime.of(21, 0);

    @Column(name = "timezone", nullable = false)
    @Builder.Default
    private String timezone = "Asia/Seoul";

    @Column(name = "marketing_consent", nullable = false)
    @Builder.Default
    private boolean marketingConsent = false;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public NotificationSettings toDomain() {
        return NotificationSettings.builder()
                .settingId(settingId)
                .userId(userId)
                .pushEnabled(pushEnabled)
                .dailyQuestionTime(dailyQuestionTime)
                .timezone(timezone)
                .marketingConsent(marketingConsent)
                .updatedAt(updatedAt)
                .build();
    }

    public static UserNotificationSettingsEntity fromDomain(NotificationSettings settings) {
        return UserNotificationSettingsEntity.builder()
                .settingId(settings.getSettingId())
                .userId(settings.getUserId())
                .pushEnabled(settings.isPushEnabled())
                .dailyQuestionTime(settings.getDailyQuestionTime())
                .timezone(settings.getTimezone())
                .marketingConsent(settings.isMarketingConsent())
                .updatedAt(settings.getUpdatedAt())
                .build();
    }

    @PrePersist
    void prePersist() {
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (dailyQuestionTime == null) {
            dailyQuestionTime = LocalTime.of(21, 0);
        }
        if (timezone == null || timezone.isBlank()) {
            timezone = "Asia/Seoul";
        }
    }
}
