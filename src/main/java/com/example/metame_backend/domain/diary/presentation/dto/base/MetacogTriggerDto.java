package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.global.common.KstTime;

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
    public static MetacogTriggerDto from(MetacogTrigger trigger) {
        return new MetacogTriggerDto(
                trigger.getTriggerId(),
                trigger.getRecordId(),
                trigger.getDomain(),
                trigger.getStatus(),
                trigger.getPredictedScore(),
                trigger.getPredictedTimeMin(),
                trigger.getPredictedSatisfaction(),
                trigger.getActualScore(),
                trigger.getActualTimeMin(),
                trigger.getActualSatisfaction(),
                trigger.getMaeScore(),
                trigger.getMaeTime(),
                trigger.getMaeSatisfaction(),
                KstTime.toKst(trigger.getCreatedAt())
        );
    }
}
