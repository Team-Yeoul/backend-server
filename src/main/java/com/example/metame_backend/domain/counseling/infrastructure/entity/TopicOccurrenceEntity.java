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
@Table(name = "topic_occurrences")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TopicOccurrenceEntity {

    @Id
    @Column(name = "occurrence_id", columnDefinition = "uuid")
    private UUID occurrenceId;

    @Column(name = "topic_id", nullable = false, columnDefinition = "uuid")
    private UUID topicId;

    @Column(name = "session_id", nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(name = "branch_id", nullable = false, columnDefinition = "uuid")
    private UUID branchId;

    @Column(name = "side_thread_id", columnDefinition = "uuid")
    private UUID sideThreadId;

    @Column(name = "local_summary", length = 4000)
    private String localSummary;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(name = "first_observed_at")
    private LocalDateTime firstObservedAt;

    @Column(name = "last_observed_at")
    private LocalDateTime lastObservedAt;

    @Column(name = "analysis_version", length = 50)
    private String analysisVersion;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
