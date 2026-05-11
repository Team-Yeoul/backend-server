package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.ScoreBasis;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "accuracy_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class AccuracyLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "log_id", updatable = false, nullable = false)
    private UUID logId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "accuracy_percent", nullable = false)
    private Integer accuracyPercent;

    @Column(name = "xp_delta", nullable = false)
    private Double xpDelta;

    @Column(name = "mae_delta", nullable = false)
    private Double maeDelta;

    @Enumerated(EnumType.STRING)
    @Column(name = "score_basis", nullable = false)
    private ScoreBasis scoreBasis;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
