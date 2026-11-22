package com.example.metame_backend.domain.notification.support;

import com.example.metame_backend.domain.notification.application.port.out.NotificationRepositoryPort;
import com.example.metame_backend.domain.notification.domain.Notification;
import com.example.metame_backend.domain.notification.domain.NotificationType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class FakeNotificationRepository implements NotificationRepositoryPort {

    private final List<Notification> store = new ArrayList<>();

    private static final Comparator<Notification> NEWEST_FIRST = Comparator
            .comparing(Notification::createdAt).thenComparing(Notification::notificationId).reversed();

    @Override
    public Notification save(Notification notification) {
        store.removeIf(n -> n.notificationId().equals(notification.notificationId()));
        store.add(notification);
        return notification;
    }

    @Override
    public boolean insertIfAbsent(Notification notification) {
        boolean duplicate = notification.dedupeKey() != null && store.stream().anyMatch(n ->
                n.userId().equals(notification.userId()) && n.type() == notification.type()
                        && notification.dedupeKey().equals(n.dedupeKey()));
        if (duplicate) {
            return false;
        }
        store.add(notification);
        return true;
    }

    @Override
    public List<Notification> findFirstPage(UUID userId, boolean includeReport, int limit) {
        return visible(userId, includeReport).stream().sorted(NEWEST_FIRST).limit(limit).toList();
    }

    @Override
    public List<Notification> findPageAfter(UUID userId, boolean includeReport, LocalDateTime createdAt, UUID id,
                                            int limit) {
        return visible(userId, includeReport).stream()
                .filter(n -> n.createdAt().isBefore(createdAt)
                        || (n.createdAt().equals(createdAt) && n.notificationId().compareTo(id) < 0))
                .sorted(NEWEST_FIRST).limit(limit).toList();
    }

    @Override
    public long countUnread(UUID userId, boolean includeReport) {
        return visible(userId, includeReport).stream().filter(n -> !n.isRead()).count();
    }

    @Override
    public int markRead(UUID userId, List<UUID> ids, LocalDateTime readAt) {
        int count = 0;
        for (int i = 0; i < store.size(); i++) {
            Notification n = store.get(i);
            boolean target = n.userId().equals(userId) && !n.isRead() && (ids == null || ids.contains(n.notificationId()));
            if (target) {
                store.set(i, new Notification(n.notificationId(), n.userId(), n.type(), n.title(), n.body(),
                        n.targetId(), n.dedupeKey(), n.createdAt(), readAt));
                count++;
            }
        }
        return count;
    }

    private List<Notification> visible(UUID userId, boolean includeReport) {
        return store.stream()
                .filter(n -> n.userId().equals(userId))
                .filter(n -> includeReport || n.type() != NotificationType.REPORT_READY)
                .toList();
    }
}
