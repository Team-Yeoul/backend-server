package com.example.metame_backend.domain.notification.domain;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 알림 한 건. dedupeKey가 있으면 (사용자, 종류, dedupeKey)마다 하나만 저장된다.
 * targetId는 피드백·코그니·리포트 id다.
 */
public record Notification(
        UUID notificationId,
        UUID userId,
        NotificationType type,
        String title,
        String body,
        String targetId,
        String dedupeKey,
        LocalDateTime createdAt,
        LocalDateTime readAt
) {
    public boolean isRead() {
        return readAt != null;
    }
}
