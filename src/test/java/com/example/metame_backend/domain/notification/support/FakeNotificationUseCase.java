package com.example.metame_backend.domain.notification.support;

import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase;
import com.example.metame_backend.domain.notification.domain.NotificationType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 알림 호출을 기록만 하는 테스트 대역. */
public class FakeNotificationUseCase implements NotificationUseCase {

    public record Recorded(UUID userId, NotificationType type, String targetId) {
    }

    private final List<Recorded> recorded = new ArrayList<>();

    @Override
    public void record(UUID userId, NotificationType type, String title, String body, String targetId) {
        recorded.add(new Recorded(userId, type, targetId));
    }

    @Override
    public boolean recordOnce(UUID userId, NotificationType type, String title, String body, String targetId,
                              String dedupeKey) {
        recorded.add(new Recorded(userId, type, targetId));
        return true;
    }

    @Override
    public NotificationPage list(UUID userId, String cursor, Integer size) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int markRead(UUID userId, List<UUID> ids) {
        return 0;
    }

    public List<Recorded> recorded() {
        return List.copyOf(recorded);
    }
}
