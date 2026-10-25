package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "batch_messages")
@IdClass(BatchMessageEntity.Id.class)
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class BatchMessageEntity {

    @jakarta.persistence.Id
    @Column(columnDefinition = "uuid")
    private UUID batchId;

    @jakarta.persistence.Id
    @Column(columnDefinition = "uuid")
    private UUID messageId;

    @Column(nullable = false)
    private int sequenceNo;

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @lombok.EqualsAndHashCode
    public static class Id implements java.io.Serializable {
        private UUID batchId;
        private UUID messageId;
    }
}
