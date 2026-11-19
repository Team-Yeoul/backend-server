package com.example.metame_backend.domain.metacognition.infrastructure.entity;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionLens;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import com.example.metame_backend.global.common.KstTime;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "metacognition_tags")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class MetacognitionTagEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "tag_id", updatable = false, nullable = false)
    private UUID tagId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "record_id")
    private UUID recordId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private MetacognitionSourceType sourceType;

    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "lens", nullable = false, length = 40)
    private MetacognitionLens lens;

    @Column(name = "depth", nullable = false)
    private int depth;

    @Column(name = "depth_reason", nullable = false, columnDefinition = "TEXT")
    private String depthReason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence_spans", nullable = false, columnDefinition = "jsonb")
    private List<String> evidenceSpans;

    @Column(name = "somatic_trigger", nullable = false)
    private boolean somaticTrigger;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "conflict_lenses", nullable = false, columnDefinition = "jsonb")
    private List<String> conflictLenses;

    @Column(name = "tie_break_rule")
    private String tieBreakRule;

    @Column(name = "llm_confidence", nullable = false)
    private double llmConfidence;

    @Column(name = "calibrated_confidence")
    private Double calibratedConfidence;

    @Column(name = "importance_weight", nullable = false)
    private double importanceWeight;

    @Column(name = "reliability_weight", nullable = false)
    private double reliabilityWeight;

    @Column(name = "psychological_score", nullable = false)
    private double psychologicalScore;

    @Column(name = "observed_score", nullable = false)
    private double observedScore;

    @Column(name = "needs_human_review", nullable = false)
    private boolean needsHumanReview;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MetacognitionTag toDomain() {
        return MetacognitionTag.builder()
                .lens(lens)
                .depth(depth)
                .depthReason(depthReason)
                .evidenceSpans(evidenceSpans != null ? evidenceSpans : List.of())
                .somaticTrigger(somaticTrigger)
                .conflictLenses((conflictLenses != null ? conflictLenses : List.<String>of()).stream()
                        .map(MetacognitionLens::valueOf)
                        .toList())
                .tieBreakRule(tieBreakRule)
                .llmConfidence(llmConfidence)
                .calibratedConfidence(calibratedConfidence)
                .importanceWeight(importanceWeight)
                .reliabilityWeight(reliabilityWeight)
                .psychologicalScore(psychologicalScore)
                .observedScore(observedScore)
                .needsHumanReview(needsHumanReview)
                .build();
    }

    public static MetacognitionTagEntity fromDomain(
            UUID userId,
            UUID recordId,
            MetacognitionSourceType sourceType,
            UUID sourceId,
            MetacognitionTag tag
    ) {
        return MetacognitionTagEntity.builder()
                .userId(userId)
                .recordId(recordId)
                .sourceType(sourceType)
                .sourceId(sourceId)
                .lens(tag.getLens())
                .depth(tag.getDepth())
                .depthReason(tag.getDepthReason())
                .evidenceSpans(tag.getEvidenceSpans())
                .somaticTrigger(tag.isSomaticTrigger())
                .conflictLenses(tag.getConflictLenses().stream().map(Enum::name).toList())
                .tieBreakRule(tag.getTieBreakRule())
                .llmConfidence(tag.getLlmConfidence())
                .calibratedConfidence(tag.getCalibratedConfidence())
                .importanceWeight(tag.getImportanceWeight())
                .reliabilityWeight(tag.getReliabilityWeight())
                .psychologicalScore(tag.getPsychologicalScore())
                .observedScore(tag.getObservedScore())
                .needsHumanReview(tag.isNeedsHumanReview())
                // 저장 시각은 UTC 로컬 시각으로 기록한다(KstTime.STORAGE). 날짜 판정은 트랜잭션의 레코드 시각을 쓴다.
                .createdAt(LocalDateTime.now(KstTime.STORAGE))
                .build();
    }
}
