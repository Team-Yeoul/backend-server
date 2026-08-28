package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface JpaUserProfileRepository extends JpaRepository<UserProfileEntity, UUID> {

    Optional<UserProfileEntity> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    @Modifying
    @Query("DELETE FROM UserProfileEntity p WHERE p.userId = :userId")
    void deleteByUserId(@Param("userId") UUID userId);
}
