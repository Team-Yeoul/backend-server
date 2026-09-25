package com.example.metame_backend.domain.counseling.infrastructure.persistence;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.LocalDateTime;
import com.example.metame_backend.domain.counseling.domain.model.ChatRole;

@Entity
@Table(name = "ai_chat_messages")
public class ChatMessageEntity {
    @Id
    @Column(columnDefinition = "uuid")
    private UUID messageId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID branchId;

    @Column(columnDefinition = "uuid")
    private UUID sideThreadId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChatRole role;

    @Column(columnDefinition = "uuid")
    private UUID activeRevisionId;

    @Column(columnDefinition = "uuid")
    private UUID selectedGenerationId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public ChatMessageEntity() {}

    public ChatMessageEntity(UUID messageId, UUID sessionId, UUID branchId, UUID sideThreadId, ChatRole role) {
        this.messageId = messageId;
        this.sessionId = sessionId;
        this.branchId = branchId;
        this.sideThreadId = sideThreadId;
        this.role = role;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public void setMessageId(UUID messageId) {
        this.messageId = messageId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public void setSessionId(UUID sessionId) {
        this.sessionId = sessionId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public void setBranchId(UUID branchId) {
        this.branchId = branchId;
    }

    public UUID getSideThreadId() {
        return sideThreadId;
    }

    public void setSideThreadId(UUID sideThreadId) {
        this.sideThreadId = sideThreadId;
    }

    public ChatRole getRole() {
        return role;
    }

    public void setRole(ChatRole role) {
        this.role = role;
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
