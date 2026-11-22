package com.example.metame_backend.domain.notification.application.event;

import com.example.metame_backend.domain.notification.domain.NotificationType;

import java.util.UUID;

/** 알림이 저장되었음을 알린다. 커밋 뒤에 푸시 발송이 이 이벤트를 받는다. */
public record NotificationCreated(
        UUID notificationId,
        UUID userId,
        NotificationType type,
        String title,
        String body,
        String targetId
) {
}
