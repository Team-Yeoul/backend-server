package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;
import java.util.Map;

public class UserTopic {
    private final UUID topicId;
    private final UUID userId;
    private String title;
    private String summary;
    private Map<String, Object> traits;
    private TopicStatus status;
    private UUID mergedIntoTopicId; // nullable
    private String analysisVersion;
    private LocalDateTime firstObservedAt;
    private LocalDateTime lastObservedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public UserTopic(UUID topicId, UUID userId, String title) {
        this.topicId = topicId;
        this.userId = userId;
        this.title = title;
        this.status = TopicStatus.ACTIVE;
        this.analysisVersion = "1.0";
        this.firstObservedAt = LocalDateTime.now();
        this.lastObservedAt = LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getTopicId() {
        return topicId;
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

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
        this.updatedAt = LocalDateTime.now();
    }

    public Map<String, Object> getTraits() {
        return traits;
    }

    public void setTraits(Map<String, Object> traits) {
        this.traits = traits;
        this.updatedAt = LocalDateTime.now();
    }

    public TopicStatus getStatus() {
        return status;
    }

    public void setStatus(TopicStatus status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getMergedIntoTopicId() {
        return mergedIntoTopicId;
    }

    public void setMergedIntoTopicId(UUID mergedIntoTopicId) {
        this.mergedIntoTopicId = mergedIntoTopicId;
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

    public LocalDateTime getLastObservedAt() {
        return lastObservedAt;
    }

    public void setLastObservedAt(LocalDateTime lastObservedAt) {
        this.lastObservedAt = lastObservedAt;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
