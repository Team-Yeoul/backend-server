package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeNotificationSettingsRepository implements NotificationSettingsRepositoryPort {

    private final Map<UUID, UserNotificationSettingsEntity> store = new LinkedHashMap<>();

    @Override
    public Optional<UserNotificationSettingsEntity> findByUserId(UUID userId) {
        return Optional.ofNullable(store.get(userId));
    }

    @Override
    public UserNotificationSettingsEntity save(UserNotificationSettingsEntity settings) {
        store.put(settings.getUserId(), settings);
        return settings;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.remove(userId);
    }
}
