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

@Entity
@Table(name = "branch_relations")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BranchRelationEntity {

    @Id
    @Column(name = "relation_id", columnDefinition = "uuid")
    private UUID relationId;

    @Column(name = "session_id", nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(name = "branch_a_id", nullable = false, columnDefinition = "uuid")
    private UUID branchAId;

    @Column(name = "branch_b_id", nullable = false, columnDefinition = "uuid")
    private UUID branchBId;

    @Column(name = "topic_id", nullable = false, columnDefinition = "uuid")
    private UUID topicId;

    @Column(name = "relation_type", nullable = false, length = 50)
    private String relationType;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(name = "relation_summary", columnDefinition = "text")
    private String relationSummary;

    @Column(name = "analysis_version", length = 50)
    private String analysisVersion;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
