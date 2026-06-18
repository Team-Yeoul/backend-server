package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface JpaMetacogTriggerRepository extends JpaRepository<MetacogTriggerEntity, UUID>, MetacogTriggerRepositoryPort {

    @Override
    List<MetacogTriggerEntity> findByRecordId(UUID recordId);

    @Override
    List<MetacogTriggerEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt);
}
