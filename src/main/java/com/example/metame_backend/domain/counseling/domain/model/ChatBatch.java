package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;
import java.util.Map;

public class ChatBatch {
    private final UUID batchId;
    private final UUID sessionId;
    private final UUID branchId;
    private final UUID sideThreadId; // nullable
    private BatchStatus status;
    private String summary;
    private Map<String, Object> semanticTraits; // JSON
    private Map<String, Object> interactionTraits; // JSON
    private String analysisVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ChatBatch(UUID batchId, UUID sessionId, UUID branchId, UUID sideThreadId, BatchStatus status) {
        this.batchId = batchId;
        this.sessionId = sessionId;
        this.branchId = branchId;
        this.sideThreadId = sideThreadId;
        this.status = status;
        this.analysisVersion = "1.0";
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getBatchId() {
        return batchId;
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

    public BatchStatus getStatus() {
        return status;
    }

    public void setStatus(BatchStatus status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
        this.updatedAt = LocalDateTime.now();
    }

    public Map<String, Object> getSemanticTraits() {
        return semanticTraits;
    }

    public void setSemanticTraits(Map<String, Object> semanticTraits) {
        this.semanticTraits = semanticTraits;
        this.updatedAt = LocalDateTime.now();
    }

    public Map<String, Object> getInteractionTraits() {
        return interactionTraits;
    }

    public void setInteractionTraits(Map<String, Object> interactionTraits) {
        this.interactionTraits = interactionTraits;
        this.updatedAt = LocalDateTime.now();
    }

    public String getAnalysisVersion() {
        return analysisVersion;
    }

    public void setAnalysisVersion(String analysisVersion) {
        this.analysisVersion = analysisVersion;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
