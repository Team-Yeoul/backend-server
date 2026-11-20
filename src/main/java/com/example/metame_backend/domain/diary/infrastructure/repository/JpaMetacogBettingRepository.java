package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogBettingEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;
import java.util.UUID;

public interface JpaMetacogBettingRepository extends JpaRepository<MetacogBettingEntity, UUID> {

    boolean existsByTriggerId(UUID triggerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MetacogBettingEntity> findByBettingId(UUID bettingId);
}
