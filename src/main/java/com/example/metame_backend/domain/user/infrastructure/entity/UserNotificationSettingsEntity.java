package com.example.metame_backend.domain.user.infrastructure.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 사용자 알림 설정 엔티티.
 * <p>
 * USERS 테이블과 1:1 관계이며, userId가 PK이자 FK 역할을 한다.
 * 사용자 생성 시 자동 생성되지 않고, 최초 PATCH 요청 시 upsert 된다.
 */
@Entity
@Table(name = "user_notification_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserNotificationSettingsEntity {

    @Id
    @Column(name = "user_id", updatable = false, nullable = false)
    private UUID userId;

    @Column(name = "daily_question_enabled", nullable = false)
    @Builder.Default
    private boolean dailyQuestionEnabled = true;

    @Column(name = "report_enabled", nullable = false)
    @Builder.Default
    private boolean reportEnabled = true;

    @Column(name = "marketing_enabled", nullable = false)
    @Builder.Default
    private boolean marketingEnabled = false;

    /**
     * 기본값으로 설정 객체를 생성한다 (최초 조회 시 DB에 없을 경우 사용).
     */
    public static UserNotificationSettingsEntity defaultFor(UUID userId) {
        return UserNotificationSettingsEntity.builder()
                .userId(userId)
                .build();
    }

    /**
     * 알림 설정을 한 번에 갱신한다 (dirty checking으로 자동 저장).
     */
    public void update(boolean dailyQuestionEnabled, boolean reportEnabled, boolean marketingEnabled) {
        this.dailyQuestionEnabled = dailyQuestionEnabled;
        this.reportEnabled = reportEnabled;
        this.marketingEnabled = marketingEnabled;
    }
}
