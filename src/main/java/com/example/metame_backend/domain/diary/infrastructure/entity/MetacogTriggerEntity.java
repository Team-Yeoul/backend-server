package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "metacog_triggers")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MetacogTriggerEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "trigger_id", updatable = false, nullable = false)
    private UUID triggerId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "record_id", nullable = false)
    private UUID recordId;

    @Enumerated(EnumType.STRING)
    @Column(name = "domain", nullable = false)
    private MetacogDomain domain;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private TriggerStatus status = TriggerStatus.PREDICTED;

    @Column(name = "predicted_score", nullable = false)
    private double predictedScore;

    @Column(name = "predicted_time_min", nullable = false)
    private double predictedTimeMin;

    @Column(name = "predicted_satisfaction", nullable = false)
    private double predictedSatisfaction;

    @Column(name = "actual_score")
    private Double actualScore;

    @Column(name = "actual_time_min")
    private Double actualTimeMin;

    @Column(name = "actual_satisfaction")
    private Double actualSatisfaction;

    @Column(name = "mae_score")
    private Double maeScore;

    @Column(name = "mae_time")
    private Double maeTime;

    @Column(name = "mae_satisfaction")
    private Double maeSatisfaction;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * created_at은 항상 UTC로 저장한다. JVM 시간대 로컬 시각은 DST 종료 시 겹치는 시각을 구분할 수 없기 때문이다.
     * 감사 리스너 대신 직접 채워서 저장 시간대를 명시한다.
     */
    @PrePersist
    void assignCreatedAtInUtc() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now(ZoneOffset.UTC);
        }
    }

    public MetacogTrigger toDomain() {
        return MetacogTrigger.builder()
                .triggerId(triggerId)
                .userId(userId)
                .recordId(recordId)
                .domain(domain)
                .status(status)
                .predictedScore(predictedScore)
                .predictedTimeMin(predictedTimeMin)
                .predictedSatisfaction(predictedSatisfaction)
                .actualScore(actualScore)
                .actualTimeMin(actualTimeMin)
                .actualSatisfaction(actualSatisfaction)
                .maeScore(maeScore)
                .maeTime(maeTime)
                .maeSatisfaction(maeSatisfaction)
                .createdAt(createdAt)
                .build();
    }

    public static MetacogTriggerEntity fromDomain(MetacogTrigger trigger) {
        return MetacogTriggerEntity.builder()
                .triggerId(trigger.getTriggerId())
                .userId(trigger.getUserId())
                .recordId(trigger.getRecordId())
                .domain(trigger.getDomain())
                .status(trigger.getStatus())
                .predictedScore(trigger.getPredictedScore())
                .predictedTimeMin(trigger.getPredictedTimeMin())
                .predictedSatisfaction(trigger.getPredictedSatisfaction())
                .actualScore(trigger.getActualScore())
                .actualTimeMin(trigger.getActualTimeMin())
                .actualSatisfaction(trigger.getActualSatisfaction())
                .maeScore(trigger.getMaeScore())
                .maeTime(trigger.getMaeTime())
                .maeSatisfaction(trigger.getMaeSatisfaction())
                .createdAt(trigger.getCreatedAt())
                .build();
    }
}
