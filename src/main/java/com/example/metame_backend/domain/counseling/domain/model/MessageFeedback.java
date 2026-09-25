package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;
import java.util.List;

public class MessageFeedback {
    private final UUID feedbackId;
    private final UUID messageId;
    private FeedbackRating rating;
    private List<String> reasonTags; // nullable
    private String feedbackText;     // nullable
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public MessageFeedback(UUID feedbackId, UUID messageId, FeedbackRating rating) {
        this.feedbackId = feedbackId;
        this.messageId = messageId;
        this.rating = rating;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getFeedbackId() {
        return feedbackId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public FeedbackRating getRating() {
        return rating;
    }

    public void setRating(FeedbackRating rating) {
        this.rating = rating;
        this.updatedAt = LocalDateTime.now();
    }

    public List<String> getReasonTags() {
        return reasonTags;
    }

    public void setReasonTags(List<String> reasonTags) {
        this.reasonTags = reasonTags;
        this.updatedAt = LocalDateTime.now();
    }

    public String getFeedbackText() {
        return feedbackText;
    }

    public void setFeedbackText(String feedbackText) {
        this.feedbackText = feedbackText;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
