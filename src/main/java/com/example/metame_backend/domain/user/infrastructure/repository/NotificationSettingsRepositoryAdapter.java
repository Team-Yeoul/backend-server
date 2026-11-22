package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class NotificationSettingsRepositoryAdapter implements NotificationSettingsRepositoryPort {

    private final JpaUserNotificationSettingsRepository jpaUserNotificationSettingsRepository;

    @Override
    public Optional<NotificationSettings> findByUserId(UUID userId) {
        return jpaUserNotificationSettingsRepository.findByUserId(userId).map(UserNotificationSettingsEntity::toDomain);
    }

    @Override
    public Optional<NotificationSettings> findByUserIdForUpdate(UUID userId) {
        return jpaUserNotificationSettingsRepository.findForUpdateByUserId(userId).map(UserNotificationSettingsEntity::toDomain);
    }

    @Override
    public NotificationSettings save(NotificationSettings settings) {
        return jpaUserNotificationSettingsRepository.save(UserNotificationSettingsEntity.fromDomain(settings)).toDomain();
    }

    @Override
    public java.util.List<NotificationSettings> findAllPushEnabled() {
        return jpaUserNotificationSettingsRepository.findAllByPushEnabledTrue().stream()
                .map(UserNotificationSettingsEntity::toDomain)
                .toList();
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jpaUserNotificationSettingsRepository.deleteByUserId(userId);
    }
}
