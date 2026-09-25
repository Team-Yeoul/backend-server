package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class ChatSession {
    private final UUID sessionId;
    private final UUID userId;
    private String title;
    private UUID activeBranchId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ChatSession(UUID sessionId, UUID userId, String title, UUID activeBranchId) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.title = title;
        this.activeBranchId = activeBranchId;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getActiveBranchId() {
        return activeBranchId;
    }

    public void setActiveBranchId(UUID activeBranchId) {
        this.activeBranchId = activeBranchId;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
