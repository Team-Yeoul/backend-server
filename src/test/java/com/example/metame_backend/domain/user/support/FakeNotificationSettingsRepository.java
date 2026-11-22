package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.domain.NotificationSettings;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeNotificationSettingsRepository implements NotificationSettingsRepositoryPort {

    private final Map<UUID, NotificationSettings> store = new LinkedHashMap<>();

    @Override
    public Optional<NotificationSettings> findByUserIdForUpdate(UUID userId) {
        return findByUserId(userId);
    }

    @Override
    public Optional<NotificationSettings> findByUserId(UUID userId) {
        return Optional.ofNullable(store.get(userId));
    }

    @Override
    public NotificationSettings save(NotificationSettings settings) {
        UUID id = settings.getSettingId() != null ? settings.getSettingId() : UUID.randomUUID();
        NotificationSettings saved = NotificationSettings.builder()
                .settingId(id)
                .userId(settings.getUserId())
                .pushEnabled(settings.isPushEnabled())
                .dailyQuestionTime(settings.getDailyQuestionTime())
                .timezone(settings.getTimezone())
                .marketingConsent(settings.isMarketingConsent())
                .updatedAt(settings.getUpdatedAt())
                .build();
        store.put(settings.getUserId(), saved);
        return saved;
    }

    @Override
    public java.util.List<NotificationSettings> findAllPushEnabled() {
        return store.values().stream().filter(NotificationSettings::isPushEnabled).toList();
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.remove(userId);
    }
}
