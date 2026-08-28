package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogBettingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JpaMetacogBettingRepository extends JpaRepository<MetacogBettingEntity, UUID> {

    boolean existsByTriggerId(UUID triggerId);
}
