package com.example.metame_backend.domain.counseling.infrastructure.persistence;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_chat_sessions")
public class ChatSessionEntity {
    @Id
    @Column(columnDefinition = "uuid")
    private UUID sessionId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID userId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "uuid")
    private UUID activeBranchId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public ChatSessionEntity() {}

    public ChatSessionEntity(UUID sessionId, UUID userId, String title, UUID activeBranchId) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.title = title;
        this.activeBranchId = activeBranchId;
    }

    // Getters & Setters
    public UUID getSessionId() {
        return sessionId;
    }

    public void setSessionId(UUID sessionId) {
        this.sessionId = sessionId;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public UUID getActiveBranchId() {
        return activeBranchId;
    }

    public void setActiveBranchId(UUID activeBranchId) {
        this.activeBranchId = activeBranchId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
