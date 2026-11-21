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
@Table(name = "topic_relations", uniqueConstraints = @UniqueConstraint(columnNames = {"from_topic_id", "to_topic_id", "relation_type"}))
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopicRelationEntity {

    @Id
    @Column(name = "relation_id", columnDefinition = "uuid")
    private UUID relationId;

    @Column(name = "from_topic_id", nullable = false, columnDefinition = "uuid")
    private UUID fromTopicId;

    @Column(name = "to_topic_id", nullable = false, columnDefinition = "uuid")
    private UUID toTopicId;

    @Enumerated(EnumType.STRING)
    @Column(name = "relation_type", nullable = false, length = 50)
    private RelationType relationType;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(name = "relation_summary", length = 4000)
    private String relationSummary;

    @Column(name = "analysis_version", length = 50)
    private String analysisVersion;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
