package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;

import java.util.Optional;
import java.util.UUID;

/**
 * 알림 설정 저장소 아웃바운드 포트.
 */
public interface NotificationSettingsRepositoryPort {

    Optional<UserNotificationSettingsEntity> findByUserId(UUID userId);

    UserNotificationSettingsEntity save(UserNotificationSettingsEntity settings);

    void deleteByUserId(UUID userId);
}
