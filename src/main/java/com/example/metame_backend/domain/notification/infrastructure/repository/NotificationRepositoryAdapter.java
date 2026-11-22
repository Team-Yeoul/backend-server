package com.example.metame_backend.domain.notification.infrastructure.repository;

import com.example.metame_backend.domain.notification.application.port.out.NotificationRepositoryPort;
import com.example.metame_backend.domain.notification.domain.Notification;
import com.example.metame_backend.domain.notification.infrastructure.entity.NotificationEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import com.example.metame_backend.domain.notification.domain.NotificationType;

@Repository
@RequiredArgsConstructor
public class NotificationRepositoryAdapter implements NotificationRepositoryPort {

    private final JpaNotificationRepository jpaNotificationRepository;

    @Override
    public Notification save(Notification notification) {
        return jpaNotificationRepository.save(NotificationEntity.fromDomain(notification)).toDomain();
    }

    @Override
    @Transactional
    public boolean insertIfAbsent(Notification notification) {
        return jpaNotificationRepository.insertIgnoringConflicts(
                notification.notificationId(), notification.userId(), notification.type().name(),
                notification.title(), notification.body(), notification.targetId(), notification.dedupeKey(),
                notification.createdAt(), notification.readAt()) == 1;
    }

    @Override
    public List<Notification> findFirstPage(UUID userId, boolean includeReport, int limit) {
        return jpaNotificationRepository
                .findFirstPage(userId, includeReport, NotificationType.REPORT_READY, PageRequest.of(0, limit))
                .stream().map(NotificationEntity::toDomain).toList();
    }

    @Override
    public List<Notification> findPageAfter(UUID userId, boolean includeReport, LocalDateTime createdAt, UUID id,
                                            int limit) {
        return jpaNotificationRepository
                .findPageAfter(userId, includeReport, NotificationType.REPORT_READY, createdAt, id,
                        PageRequest.of(0, limit))
                .stream().map(NotificationEntity::toDomain).toList();
    }

    @Override
    public long countUnread(UUID userId, boolean includeReport) {
        return jpaNotificationRepository.countUnread(userId, includeReport, NotificationType.REPORT_READY);
    }

    @Override
    @Transactional
    public int markRead(UUID userId, List<UUID> ids, LocalDateTime readAt) {
        return ids == null
                ? jpaNotificationRepository.markAllRead(userId, readAt)
                : jpaNotificationRepository.markReadByIds(userId, ids, readAt);
    }
}
