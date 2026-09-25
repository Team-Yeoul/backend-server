package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class ChatMessage {
    private final UUID messageId;
    private final UUID sessionId;
    private final UUID branchId;
    private final UUID sideThreadId; // nullable
    private final ChatRole role;
    private UUID activeRevisionId; // nullable
    private UUID selectedGenerationId; // nullable (assistant only)
    private final LocalDateTime createdAt;

    public ChatMessage(UUID messageId, UUID sessionId, UUID branchId, UUID sideThreadId, ChatRole role) {
        this.messageId = messageId;
        this.sessionId = sessionId;
        this.branchId = branchId;
        this.sideThreadId = sideThreadId;
        this.role = role;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getMessageId() {
        return messageId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public UUID getSideThreadId() {
        return sideThreadId;
    }

    public ChatRole getRole() {
        return role;
    }

    public UUID getActiveRevisionId() {
        return activeRevisionId;
    }

    public void setActiveRevisionId(UUID activeRevisionId) {
        this.activeRevisionId = activeRevisionId;
    }

    public UUID getSelectedGenerationId() {
        return selectedGenerationId;
    }

    public void setSelectedGenerationId(UUID selectedGenerationId) {
        this.selectedGenerationId = selectedGenerationId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
