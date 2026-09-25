package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.MessageGeneration;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_chat_message_generations")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageGenerationEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID generationId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID messageId;

    @Column(nullable = false)
    private int generationNo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    private boolean isSelected;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public MessageGeneration toDomain() {
        return MessageGeneration.builder()
                .generationId(this.generationId)
                .messageId(this.messageId)
                .generationNo(this.generationNo)
                .content(this.content)
                .isSelected(this.isSelected)
                .createdAt(this.createdAt)
                .build();
    }

    public static MessageGenerationEntity fromDomain(MessageGeneration domain) {
        return MessageGenerationEntity.builder()
                .generationId(domain.getGenerationId())
                .messageId(domain.getMessageId())
                .generationNo(domain.getGenerationNo())
                .content(domain.getContent())
                .isSelected(domain.isSelected())
                .createdAt(domain.getCreatedAt())
                .build();
    }
}
