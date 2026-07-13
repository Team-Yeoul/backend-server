package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogBettingEntity;

import java.util.Optional;
import java.util.UUID;

public interface MetacogBettingRepositoryPort {

    MetacogBettingEntity save(MetacogBettingEntity entity);

    Optional<MetacogBettingEntity> findById(UUID bettingId);

    boolean existsByTriggerId(UUID triggerId);
}
