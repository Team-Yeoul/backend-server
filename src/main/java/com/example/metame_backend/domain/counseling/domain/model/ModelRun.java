package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class ModelRun {
    private final UUID runId;
    private final UUID parentRunId; // nullable - for hierarchical runs
    private final UUID requestId;
    private String purpose;
    private String provider;
    private String modelId;
    private String role;
    private long inputTokenCount;
    private long outputTokenCount;
    private long latencyMs;
    private String status;
    private String promptVersion;
    private LocalDateTime createdAt;

    public ModelRun(UUID runId, UUID requestId, String provider, String modelId) {
        this.runId = runId;
        this.requestId = requestId;
        this.parentRunId = null;
        this.provider = provider;
        this.modelId = modelId;
        this.createdAt = LocalDateTime.now();
    }

    public ModelRun(UUID runId, UUID requestId, UUID parentRunId, String provider, String modelId) {
        this.runId = runId;
        this.requestId = requestId;
        this.parentRunId = parentRunId;
        this.provider = provider;
        this.modelId = modelId;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getRunId() {
        return runId;
    }

    public UUID getParentRunId() {
        return parentRunId;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getModelId() {
        return modelId;
    }

    public void setModelId(String modelId) {
        this.modelId = modelId;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public long getInputTokenCount() {
        return inputTokenCount;
    }

    public void setInputTokenCount(long inputTokenCount) {
        this.inputTokenCount = inputTokenCount;
    }

    public long getOutputTokenCount() {
        return outputTokenCount;
    }

    public void setOutputTokenCount(long outputTokenCount) {
        this.outputTokenCount = outputTokenCount;
    }

    public long getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(long latencyMs) {
        this.latencyMs = latencyMs;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public void setPromptVersion(String promptVersion) {
        this.promptVersion = promptVersion;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
