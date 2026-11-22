package com.example.metame_backend.domain.notification.presentation.dto.response;

import com.example.metame_backend.domain.notification.domain.Notification;
import com.example.metame_backend.domain.notification.domain.NotificationType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record NotificationResponse(
        UUID notificationId,
        NotificationType type,
        String title,
        String body,
        String targetId,
        LocalDateTime createdAt,
        boolean read
) {

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.notificationId(), notification.type(), notification.title(),
                notification.body(), notification.targetId(), notification.createdAt(), notification.isRead());
    }

    public record ListResponse(List<NotificationResponse> items, String nextCursor, long unreadCount) {
    }
}
