package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/**
 * JPA 기반 사용자 프로필 저장소.
 */
public interface JpaUserProfileRepository extends JpaRepository<UserProfileEntity, UUID>, UserProfileRepositoryPort {

    @Override
    Optional<UserProfileEntity> findByUserId(UUID userId);

    @Override
    boolean existsByUserId(UUID userId);

    @Override
    @Modifying
    @Query("DELETE FROM UserProfileEntity p WHERE p.userId = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
