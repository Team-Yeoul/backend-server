package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class SideThread {
    private final UUID sideThreadId;
    private final UUID sessionId;
    private final UUID branchId;
    private final UUID anchorMessageId; // 어떤 Message에서 파생됐는가
    private final LocalDateTime createdAt;

    public SideThread(UUID sideThreadId, UUID sessionId, UUID branchId, UUID anchorMessageId) {
        this.sideThreadId = sideThreadId;
        this.sessionId = sessionId;
        this.branchId = branchId;
        this.anchorMessageId = anchorMessageId;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getSideThreadId() {
        return sideThreadId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public UUID getAnchorMessageId() {
        return anchorMessageId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
