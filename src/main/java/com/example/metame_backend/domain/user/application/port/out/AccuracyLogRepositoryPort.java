package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccuracyLogRepositoryPort {

    Optional<AccuracyLogEntity> findTopByUserIdOrderByCreatedAtDesc(UUID userId);

    List<AccuracyLogEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<AccuracyLogEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt);

    AccuracyLogEntity save(AccuracyLogEntity accuracyLog);

    void deleteByUserId(UUID userId);
}
