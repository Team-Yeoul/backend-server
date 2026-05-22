package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;

import java.util.Optional;
import java.util.UUID;

/**
 * 사용자 프로필 저장소 아웃바운드 포트.
 */
public interface UserProfileRepositoryPort {

    Optional<UserProfileEntity> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    UserProfileEntity save(UserProfileEntity profile);

    void deleteByUserId(UUID userId);
}
