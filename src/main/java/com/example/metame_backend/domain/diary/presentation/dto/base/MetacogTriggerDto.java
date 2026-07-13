package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;

import java.time.LocalDateTime;
import java.util.UUID;

public record MetacogTriggerDto(
        UUID triggerId,
        UUID recordId,
        MetacogDomain domain,
        TriggerStatus status,
        double predictedScore,
        double predictedTimeMin,
        double predictedSatisfaction,
        Double actualScore,
        Double actualTimeMin,
        Double actualSatisfaction,
        Double maeScore,
        Double maeTime,
        Double maeSatisfaction,
        LocalDateTime createdAt
) {
    public static MetacogTriggerDto from(MetacogTriggerEntity entity) {
        return new MetacogTriggerDto(
                entity.getTriggerId(),
                entity.getRecordId(),
                entity.getDomain(),
                entity.getStatus(),
                entity.getPredictedScore(),
                entity.getPredictedTimeMin(),
                entity.getPredictedSatisfaction(),
                entity.getActualScore(),
                entity.getActualTimeMin(),
                entity.getActualSatisfaction(),
                entity.getMaeScore(),
                entity.getMaeTime(),
                entity.getMaeSatisfaction(),
                entity.getCreatedAt()
        );
    }
}
