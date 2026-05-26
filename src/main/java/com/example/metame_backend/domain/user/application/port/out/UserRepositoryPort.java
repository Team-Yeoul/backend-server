package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;

import java.util.Optional;
import java.util.UUID;

public interface UserRepositoryPort {

    Optional<UserEntity> findById(UUID userId);

    Optional<UserEntity> findByEmail(String email);

    boolean existsById(UUID userId);

    boolean existsByEmail(String email);

    UserEntity save(UserEntity user);

    void delete(UserEntity user);
}
