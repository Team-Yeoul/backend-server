package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class TopicRelation {
    private final UUID relationId;
    private final UUID fromTopicId;
    private final UUID toTopicId;
    private TopicRelationType relationType;
    private double confidence;
    private String relationSummary; // nullable
    private String analysisVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TopicRelation(UUID relationId, UUID fromTopicId, UUID toTopicId, TopicRelationType relationType) {
        this.relationId = relationId;
        this.fromTopicId = fromTopicId;
        this.toTopicId = toTopicId;
        this.relationType = relationType;
        this.analysisVersion = "1.0";
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getRelationId() {
        return relationId;
    }

    public UUID getFromTopicId() {
        return fromTopicId;
    }

    public UUID getToTopicId() {
        return toTopicId;
    }

    public TopicRelationType getRelationType() {
        return relationType;
    }

    public void setRelationType(TopicRelationType relationType) {
        this.relationType = relationType;
        this.updatedAt = LocalDateTime.now();
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
        this.updatedAt = LocalDateTime.now();
    }

    public String getRelationSummary() {
        return relationSummary;
    }

    public void setRelationSummary(String relationSummary) {
        this.relationSummary = relationSummary;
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
