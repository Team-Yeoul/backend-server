package com.example.metame_backend.domain.counseling.infrastructure.persistence;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_chat_branches")
public class ChatBranchEntity {
    @Id
    @Column(columnDefinition = "uuid")
    private UUID branchId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(columnDefinition = "uuid")
    private UUID parentBranchId;

    @Column(columnDefinition = "uuid")
    private UUID forkMessageId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public ChatBranchEntity() {}

    public ChatBranchEntity(UUID branchId, UUID sessionId, UUID parentBranchId, UUID forkMessageId) {
        this.branchId = branchId;
        this.sessionId = sessionId;
        this.parentBranchId = parentBranchId;
        this.forkMessageId = forkMessageId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public void setBranchId(UUID branchId) {
        this.branchId = branchId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public void setSessionId(UUID sessionId) {
        this.sessionId = sessionId;
    }

    public UUID getParentBranchId() {
        return parentBranchId;
    }

    public void setParentBranchId(UUID parentBranchId) {
        this.parentBranchId = parentBranchId;
    }

    public UUID getForkMessageId() {
        return forkMessageId;
    }

    public void setForkMessageId(UUID forkMessageId) {
        this.forkMessageId = forkMessageId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
