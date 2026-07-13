package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * JPA 기반 알림 설정 저장소.
 * <p>
 * userId가 PK이므로 findById(userId)로 직접 조회, deleteById(userId)로 직접 삭제.
 */
public interface JpaUserNotificationSettingsRepository
        extends JpaRepository<UserNotificationSettingsEntity, UUID>, NotificationSettingsRepositoryPort {
    // JpaRepository의 findById, save, deleteById가 Port 메서드와 시그니처 일치
}
