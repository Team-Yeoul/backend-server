package com.example.metame_backend.domain.user.infrastructure.entity;

import jakarta.persistence.*;
import lombok.*;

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
    @GeneratedValue(strategy = GenerationType.UUID)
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

    public static UserNotificationSettingsEntity defaultFor(UUID userId) {
        return UserNotificationSettingsEntity.builder()
                .userId(userId)
                .build();
    }

    public void update(boolean dailyQuestionEnabled, boolean reportEnabled, boolean marketingEnabled) {
        this.pushEnabled = dailyQuestionEnabled || reportEnabled;
        this.marketingConsent = marketingEnabled;
        this.updatedAt = LocalDateTime.now();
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
