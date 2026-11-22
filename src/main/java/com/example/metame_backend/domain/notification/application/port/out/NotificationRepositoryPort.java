package com.example.metame_backend.domain.notification.application.port.out;

import com.example.metame_backend.domain.notification.domain.Notification;
import com.example.metame_backend.domain.notification.domain.NotificationType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface NotificationRepositoryPort {

    Notification save(Notification notification);

    boolean existsByUserIdAndTypeAndDedupeKey(UUID userId, NotificationType type, String dedupeKey);

    /** 최신순 첫 페이지. includeReport가 false면 리포트 알림을 뺀다(민감정보 동의 철회 사용자). */
    List<Notification> findFirstPage(UUID userId, boolean includeReport, int limit);

    /** 커서(createdAt, id)보다 오래된 알림을 최신순으로. */
    List<Notification> findPageAfter(UUID userId, boolean includeReport, LocalDateTime createdAt, UUID id, int limit);

    long countUnread(UUID userId, boolean includeReport);

    /** ids가 null이면 모두 읽음 처리한다. 다른 사용자의 알림은 건드리지 않는다. 바뀐 행 수를 돌려준다. */
    int markRead(UUID userId, List<UUID> ids, LocalDateTime readAt);
}
