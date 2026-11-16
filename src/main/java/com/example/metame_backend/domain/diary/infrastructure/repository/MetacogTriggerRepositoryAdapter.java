package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MetacogTriggerRepositoryAdapter implements MetacogTriggerRepositoryPort {

    private final JpaMetacogTriggerRepository jpaMetacogTriggerRepository;

    @Override
    public MetacogTrigger save(MetacogTrigger trigger) {
        return jpaMetacogTriggerRepository.save(MetacogTriggerEntity.fromDomain(trigger)).toDomain();
    }

    @Override
    public Optional<MetacogTrigger> findById(UUID triggerId) {
        return jpaMetacogTriggerRepository.findById(triggerId).map(MetacogTriggerEntity::toDomain);
    }

    @Override
    public Optional<MetacogTrigger> findByIdForUpdate(UUID triggerId) {
        return jpaMetacogTriggerRepository.findByTriggerId(triggerId).map(MetacogTriggerEntity::toDomain);
    }

    @Override
    public List<MetacogTrigger> findByRecordId(UUID recordId) {
        return jpaMetacogTriggerRepository.findByRecordId(recordId).stream()
                .map(MetacogTriggerEntity::toDomain)
                .toList();
    }

    @Override
    public List<MetacogTrigger> findCompletedByUserBetween(UUID userId, LocalDateTime fromInclusive,
                                                           LocalDateTime toExclusive) {
        return jpaMetacogTriggerRepository.findInPeriod(userId, TriggerStatus.COMPLETED, fromInclusive, toExclusive).stream()
                .map(MetacogTriggerEntity::toDomain)
                .toList();
    }
}
