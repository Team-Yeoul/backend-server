package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * JPA 기반 알림 설정 저장소.
 * <p>
 * PK는 setting_id이고 user_id는 UNIQUE 컬럼이므로, findByUserId/deleteByUserId는
 * Spring Data JPA 메서드 이름 파생 쿼리로 동작한다 (JpaRepository의 findById와는 다름).
 */
public interface JpaUserNotificationSettingsRepository
        extends JpaRepository<UserNotificationSettingsEntity, UUID>, NotificationSettingsRepositoryPort {
}
