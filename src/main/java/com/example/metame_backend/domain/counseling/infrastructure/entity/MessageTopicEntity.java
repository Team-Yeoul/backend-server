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
@Table(name = "message_topics")
@IdClass(MessageTopicEntity.Id.class)
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class MessageTopicEntity {

    @jakarta.persistence.Id
    @Column(name = "message_id", columnDefinition = "uuid")
    private UUID messageId;

    @jakarta.persistence.Id
    @Column(name = "topic_id", columnDefinition = "uuid")
    private UUID topicId;

    @Column(name = "relevance_score", precision = 5, scale = 4)
    private BigDecimal relevanceScore;

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Id implements java.io.Serializable {
        private UUID messageId;
        private UUID topicId;
    }
}
