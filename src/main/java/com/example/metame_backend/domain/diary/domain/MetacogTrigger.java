package com.example.metame_backend.domain.diary.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class MetacogTrigger {

    private final UUID triggerId;
    private final UUID userId;
    private final UUID recordId;
    private final MetacogDomain domain;
    @With @Builder.Default private final TriggerStatus status = TriggerStatus.PREDICTED;
    private final double predictedScore;
    private final double predictedTimeMin;
    private final double predictedSatisfaction;
    @With private final Double actualScore;
    @With private final Double actualTimeMin;
    @With private final Double actualSatisfaction;
    @With private final Double maeScore;
    @With private final Double maeTime;
    @With private final Double maeSatisfaction;
    private final LocalDateTime createdAt;

    public boolean hasActualResult() {
        return actualScore != null && actualTimeMin != null && actualSatisfaction != null;
    }

    public boolean isCompleted() {
        return status == TriggerStatus.COMPLETED;
    }

    public MetacogTrigger submitResult(double actualScore, double actualTimeMin, double actualSatisfaction) {
        return this.withActualScore(actualScore)
                .withActualTimeMin(actualTimeMin)
                .withActualSatisfaction(actualSatisfaction)
                .withMaeScore(Math.abs(predictedScore - actualScore))
                .withMaeTime(Math.abs(predictedTimeMin - actualTimeMin))
                .withMaeSatisfaction(Math.abs(predictedSatisfaction - actualSatisfaction))
                .withStatus(TriggerStatus.COMPLETED);
    }
}
