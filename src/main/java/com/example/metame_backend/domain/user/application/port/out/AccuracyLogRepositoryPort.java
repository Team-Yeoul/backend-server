package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 정확도 로그 저장소 아웃바운드 포트.
 */
public interface AccuracyLogRepositoryPort {

    Optional<AccuracyLogEntity> findTopByUserIdOrderByCreatedAtDesc(UUID userId);

    List<AccuracyLogEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    AccuracyLogEntity save(AccuracyLogEntity accuracyLog);

    void deleteByUserId(UUID userId);
}
