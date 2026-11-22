package com.example.metame_backend.domain.notification.infrastructure.entity;

import com.example.metame_backend.domain.notification.domain.Notification;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class NotificationEntity {

    @Id
    @Column(name = "notification_id")
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private NotificationType type;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "body", nullable = false, length = 300)
    private String body;

    @Column(name = "target_id", length = 100)
    private String targetId;

    @Column(name = "dedupe_key", length = 100)
    private String dedupeKey;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    public Notification toDomain() {
        return new Notification(id, userId, type, title, body, targetId, dedupeKey, createdAt, readAt);
    }

    public static NotificationEntity fromDomain(Notification notification) {
        return NotificationEntity.builder()
                .id(notification.notificationId())
                .userId(notification.userId())
                .type(notification.type())
                .title(notification.title())
                .body(notification.body())
                .targetId(notification.targetId())
                .dedupeKey(notification.dedupeKey())
                .createdAt(notification.createdAt())
                .readAt(notification.readAt())
                .build();
    }
}
