package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.NotificationSettings;

import java.util.Optional;
import java.util.UUID;

/**
 * 알림 설정 저장소 아웃바운드 포트.
 */
public interface NotificationSettingsRepositoryPort {

    Optional<NotificationSettings> findByUserId(UUID userId);

    /** 같은 사용자의 알림 설정 변경을 직렬화하기 위해 행 잠금(PESSIMISTIC_WRITE)을 걸고 조회한다. 트랜잭션 안에서만 호출한다. */
    Optional<NotificationSettings> findByUserIdForUpdate(UUID userId);

    NotificationSettings save(NotificationSettings settings);

    /** 푸시가 켜진 모든 사용자의 알림 설정. 기록 리마인더 배치가 쓴다. */
    java.util.List<NotificationSettings> findAllPushEnabled();

    void deleteByUserId(UUID userId);
}
