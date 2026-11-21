package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.Column;
import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "occurrence_batches")
@IdClass(OccurrenceBatchEntity.Id.class)
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class OccurrenceBatchEntity {

    @jakarta.persistence.Id
    @Column(name = "occurrence_id", columnDefinition = "uuid")
    private UUID occurrenceId;

    @jakarta.persistence.Id
    @Column(name = "batch_id", columnDefinition = "uuid")
    private UUID batchId;

    @Column(name = "relevance_score", precision = 5, scale = 4)
    private BigDecimal relevanceScore;

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Id implements java.io.Serializable {
        private UUID occurrenceId;
        private UUID batchId;
    }
}
