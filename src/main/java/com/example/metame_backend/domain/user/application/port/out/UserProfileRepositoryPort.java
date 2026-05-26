package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;

import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepositoryPort {

    Optional<UserProfileEntity> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    UserProfileEntity save(UserProfileEntity profile);

    void deleteByUserId(UUID userId);
}
