package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JpaUserRepository extends JpaRepository<UserEntity, UUID>, UserRepositoryPort {

    @Override
    Optional<UserEntity> findByEmail(String email);

    @Override
    boolean existsByEmail(String email);
}
