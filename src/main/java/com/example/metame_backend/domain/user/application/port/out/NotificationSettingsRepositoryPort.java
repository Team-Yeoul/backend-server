package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.NotificationSettings;

import java.util.Optional;
import java.util.UUID;

/**
 * 알림 설정 저장소 아웃바운드 포트.
 */
public interface NotificationSettingsRepositoryPort {

    Optional<NotificationSettings> findByUserId(UUID userId);

    NotificationSettings save(NotificationSettings settings);

    void deleteByUserId(UUID userId);
}
