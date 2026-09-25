package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class InsightEvidence {
    private final UUID evidenceId;
    private final UUID insightId;
    private final UUID messageId;        // nullable
    private final UUID batchId;          // nullable
    private final UUID recordId;         // nullable (diary record)
    private final UUID triggerId;        // nullable (metacog trigger)
    private final UUID mirrorId;         // nullable (objective mirror)
    private Polarity polarity;
    private double sourceReliability;
    private double explicitness;
    private UUID independenceGroupId;
    private double weight; // calculated cache
    private LocalDateTime createdAt;

    public InsightEvidence(UUID evidenceId, UUID insightId, Polarity polarity) {
        this.evidenceId = evidenceId;
        this.insightId = insightId;
        this.polarity = polarity;
        // One of the sources must be set by caller
        this.messageId = null;
        this.batchId = null;
        this.recordId = null;
        this.triggerId = null;
        this.mirrorId = null;
        this.createdAt = LocalDateTime.now();
    }

    // Builder pattern for flexible evidence creation
    public InsightEvidence(UUID evidenceId, UUID insightId, UUID messageId, UUID batchId,
                           UUID recordId, UUID triggerId, UUID mirrorId, Polarity polarity) {
        this.evidenceId = evidenceId;
        this.insightId = insightId;
        this.messageId = messageId;
        this.batchId = batchId;
        this.recordId = recordId;
        this.triggerId = triggerId;
        this.mirrorId = mirrorId;
        this.polarity = polarity;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getEvidenceId() {
        return evidenceId;
    }

    public UUID getInsightId() {
        return insightId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public UUID getRecordId() {
        return recordId;
    }

    public UUID getTriggerId() {
        return triggerId;
    }

    public UUID getMirrorId() {
        return mirrorId;
    }

    public Polarity getPolarity() {
        return polarity;
    }

    public void setPolarity(Polarity polarity) {
        this.polarity = polarity;
    }

    public double getSourceReliability() {
        return sourceReliability;
    }

    public void setSourceReliability(double sourceReliability) {
        this.sourceReliability = sourceReliability;
    }

    public double getExplicitness() {
        return explicitness;
    }

    public void setExplicitness(double explicitness) {
        this.explicitness = explicitness;
    }

    public UUID getIndependenceGroupId() {
        return independenceGroupId;
    }

    public void setIndependenceGroupId(UUID independenceGroupId) {
        this.independenceGroupId = independenceGroupId;
    }

    public double getWeight() {
        return weight;
    }

    public void setWeight(double weight) {
        this.weight = weight;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
