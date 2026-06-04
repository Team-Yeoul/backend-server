package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MetacogTriggerRepositoryPort {

    MetacogTriggerEntity save(MetacogTriggerEntity entity);

    Optional<MetacogTriggerEntity> findById(UUID triggerId);

    List<MetacogTriggerEntity> findByRecordId(UUID recordId);
}
