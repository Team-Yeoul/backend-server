package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;

@Entity
@Table(name = "user_insights")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserInsightEntity {
    // embedding(vector)은 매핑하지 않는다.
    @Id
    @Column(name = "insight_id", columnDefinition = "uuid")
    private UUID insightId;

    @Column(name = "user_id", nullable = false, columnDefinition = "uuid")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "insight_type", nullable = false, length = 50)
    private InsightType insightType;

    @Column(nullable = false, length = 4000)
    private String content;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(precision = 5, scale = 4)
    private BigDecimal stability;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InsightStatus status;

    @Column(name = "analysis_version", length = 50)
    private String analysisVersion;

    @Column(name = "first_observed_at")
    private LocalDateTime firstObservedAt;

    @Column(name = "last_reinforced_at")
    private LocalDateTime lastReinforcedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
