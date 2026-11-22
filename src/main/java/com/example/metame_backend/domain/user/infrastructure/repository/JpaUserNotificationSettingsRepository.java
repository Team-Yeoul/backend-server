package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/**
 * JPA 기반 알림 설정 저장소.
 * <p>
 * PK는 setting_id이고 user_id는 UNIQUE 컬럼이므로, findByUserId/deleteByUserId는
 * Spring Data JPA 메서드 이름 파생 쿼리로 동작한다 (JpaRepository의 findById와는 다름).
 */
public interface JpaUserNotificationSettingsRepository extends JpaRepository<UserNotificationSettingsEntity, UUID> {

    Optional<UserNotificationSettingsEntity> findByUserId(UUID userId);

    java.util.List<UserNotificationSettingsEntity> findAllByPushEnabledTrue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from UserNotificationSettingsEntity s where s.userId = :userId")
    Optional<UserNotificationSettingsEntity> findForUpdateByUserId(@Param("userId") UUID userId);

    @Modifying
    @Query("DELETE FROM UserNotificationSettingsEntity s WHERE s.userId = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
