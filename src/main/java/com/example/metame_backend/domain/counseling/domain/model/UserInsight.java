package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class UserInsight {
    private final UUID insightId;
    private final UUID userId;
    private InsightType insightType;
    private String content;
    private double confidence;
    private double stability;
    private InsightStatus status;
    private String analysisVersion;
    private LocalDateTime firstObservedAt;
    private LocalDateTime lastReinforcedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public UserInsight(UUID insightId, UUID userId, InsightType insightType, String content) {
        this.insightId = insightId;
        this.userId = userId;
        this.insightType = insightType;
        this.content = content;
        this.status = InsightStatus.ACTIVE;
        this.analysisVersion = "1.0";
        this.firstObservedAt = LocalDateTime.now();
        this.lastReinforcedAt = LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getInsightId() {
        return insightId;
    }

    public UUID getUserId() {
        return userId;
    }

    public InsightType getInsightType() {
        return insightType;
    }

    public void setInsightType(InsightType insightType) {
        this.insightType = insightType;
        this.updatedAt = LocalDateTime.now();
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
        this.updatedAt = LocalDateTime.now();
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
        this.updatedAt = LocalDateTime.now();
    }

    public double getStability() {
        return stability;
    }

    public void setStability(double stability) {
        this.stability = stability;
        this.updatedAt = LocalDateTime.now();
    }

    public InsightStatus getStatus() {
        return status;
    }

    public void setStatus(InsightStatus status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    public String getAnalysisVersion() {
        return analysisVersion;
    }

    public void setAnalysisVersion(String analysisVersion) {
        this.analysisVersion = analysisVersion;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getFirstObservedAt() {
        return firstObservedAt;
    }

    public LocalDateTime getLastReinforcedAt() {
        return lastReinforcedAt;
    }

    public void setLastReinforcedAt(LocalDateTime lastReinforcedAt) {
        this.lastReinforcedAt = lastReinforcedAt;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
