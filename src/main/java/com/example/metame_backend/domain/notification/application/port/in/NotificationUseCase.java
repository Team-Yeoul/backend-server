package com.example.metame_backend.domain.notification.application.port.in;

import com.example.metame_backend.domain.notification.domain.Notification;
import com.example.metame_backend.domain.notification.domain.NotificationType;

import java.util.List;
import java.util.UUID;

public interface NotificationUseCase {

    /** 알림을 저장한다. 다른 도메인 이벤트에서 호출한다. */
    void record(UUID userId, NotificationType type, String title, String body, String targetId);

    /** 같은 dedupeKey의 알림이 이미 있으면 저장하지 않고 false를 돌려준다. */
    boolean recordOnce(UUID userId, NotificationType type, String title, String body, String targetId, String dedupeKey);

    NotificationPage list(UUID userId, String cursor, Integer size);

    /** ids가 비어 있으면 모두 읽음. 바뀐 행 수를 돌려준다. */
    int markRead(UUID userId, List<UUID> ids);

    record NotificationPage(List<Notification> items, String nextCursor, long unreadCount) {
    }
}
