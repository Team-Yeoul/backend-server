package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JpaAccuracyLogRepository extends JpaRepository<AccuracyLogEntity, UUID> {

    Optional<AccuracyLogEntity> findTopByUserIdOrderByCreatedAtDesc(UUID userId);
}
