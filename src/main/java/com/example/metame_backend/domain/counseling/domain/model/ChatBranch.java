package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class ChatBranch {
    private final UUID branchId;
    private final UUID sessionId;
    private final UUID parentBranchId; // nullable - null이면 main branch
    private final UUID forkMessageId;  // nullable - 어디서 fork됐는지
    private final LocalDateTime createdAt;

    public ChatBranch(UUID branchId, UUID sessionId, UUID parentBranchId, UUID forkMessageId) {
        this.branchId = branchId;
        this.sessionId = sessionId;
        this.parentBranchId = parentBranchId;
        this.forkMessageId = forkMessageId;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getBranchId() {
        return branchId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getParentBranchId() {
        return parentBranchId;
    }

    public UUID getForkMessageId() {
        return forkMessageId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isMainBranch() {
        return parentBranchId == null;
    }
}
