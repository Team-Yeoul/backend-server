package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class MessageGeneration {
    private final UUID generationId;
    private final UUID messageId;
    private final int generationNo;
    private final String content;
    private boolean isSelected;
    private final LocalDateTime createdAt;

    public MessageGeneration(UUID generationId, UUID messageId, int generationNo, String content, boolean isSelected) {
        this.generationId = generationId;
        this.messageId = messageId;
        this.generationNo = generationNo;
        this.content = content;
        this.isSelected = isSelected;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getGenerationId() {
        return generationId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public int getGenerationNo() {
        return generationNo;
    }

    public String getContent() {
        return content;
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
