package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "accuracy_logs", indexes = {
        @Index(name = "idx_accuracy_logs_user_id", columnList = "user_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class AccuracyLogEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "log_id", updatable = false, nullable = false)
    private UUID logId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "accuracy_percent", nullable = false)
    private BigDecimal accuracyPercent;

    @Column(name = "xp_delta", nullable = false)
    private Double xpDelta;

    @Column(name = "mae_delta", nullable = false)
    private Double maeDelta;

    @Enumerated(EnumType.STRING)
    @Column(name = "score_basis", nullable = false)
    private ScoreBasis scoreBasis;

    @Column(name = "record_id")
    private UUID recordId;

    @Column(name = "trigger_id")
    private UUID triggerId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public AccuracyLog toDomain() {
        return AccuracyLog.builder()
                .logId(logId)
                .userId(userId)
                .accuracyPercent(accuracyPercent)
                .xpDelta(xpDelta)
                .maeDelta(maeDelta)
                .scoreBasis(scoreBasis)
                .recordId(recordId)
                .triggerId(triggerId)
                .createdAt(createdAt)
                .build();
    }

    public static AccuracyLogEntity fromDomain(AccuracyLog log) {
        return AccuracyLogEntity.builder()
                .logId(log.getLogId())
                .userId(log.getUserId())
                .accuracyPercent(log.getAccuracyPercent())
                .xpDelta(log.getXpDelta())
                .maeDelta(log.getMaeDelta())
                .scoreBasis(log.getScoreBasis())
                .recordId(log.getRecordId())
                .triggerId(log.getTriggerId())
                .build();
    }
}
