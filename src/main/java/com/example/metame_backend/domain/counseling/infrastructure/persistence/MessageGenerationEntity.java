package com.example.metame_backend.domain.counseling.infrastructure.persistence;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_chat_message_generations")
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
    private LocalDateTime createdAt = LocalDateTime.now();

    public MessageGenerationEntity() {}

    public MessageGenerationEntity(UUID generationId, UUID messageId, int generationNo, String content, boolean isSelected) {
        this.generationId = generationId;
        this.messageId = messageId;
        this.generationNo = generationNo;
        this.content = content;
        this.isSelected = isSelected;
    }

    public UUID getGenerationId() {
        return generationId;
    }

    public void setGenerationId(UUID generationId) {
        this.generationId = generationId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public void setMessageId(UUID messageId) {
        this.messageId = messageId;
    }

    public int getGenerationNo() {
        return generationNo;
    }

    public void setGenerationNo(int generationNo) {
        this.generationNo = generationNo;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        isSelected = selected;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
