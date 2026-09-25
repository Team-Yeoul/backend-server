package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;
import java.util.Map;

public class TopicOccurrence {
    private final UUID occurrenceId;
    private final UUID topicId;
    private final UUID sessionId;
    private final UUID branchId;
    private final UUID sideThreadId; // nullable
    private String localSummary;
    private Map<String, Object> localTraits;
    private double confidence;
    private LocalDateTime firstObservedAt;
    private LocalDateTime lastObservedAt;
    private String analysisVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TopicOccurrence(UUID occurrenceId, UUID topicId, UUID sessionId, UUID branchId, UUID sideThreadId) {
        this.occurrenceId = occurrenceId;
        this.topicId = topicId;
        this.sessionId = sessionId;
        this.branchId = branchId;
        this.sideThreadId = sideThreadId;
        this.analysisVersion = "1.0";
        this.firstObservedAt = LocalDateTime.now();
        this.lastObservedAt = LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getOccurrenceId() {
        return occurrenceId;
    }

    public UUID getTopicId() {
        return topicId;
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

    public String getLocalSummary() {
        return localSummary;
    }

    public void setLocalSummary(String localSummary) {
        this.localSummary = localSummary;
        this.updatedAt = LocalDateTime.now();
    }

    public Map<String, Object> getLocalTraits() {
        return localTraits;
    }

    public void setLocalTraits(Map<String, Object> localTraits) {
        this.localTraits = localTraits;
        this.updatedAt = LocalDateTime.now();
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getFirstObservedAt() {
        return firstObservedAt;
    }

    public LocalDateTime getLastObservedAt() {
        return lastObservedAt;
    }

    public void setLastObservedAt(LocalDateTime lastObservedAt) {
        this.lastObservedAt = lastObservedAt;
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
