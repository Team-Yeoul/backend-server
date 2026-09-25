package com.example.metame_backend.domain.counseling.domain.model;

import java.util.UUID;
import java.time.LocalDateTime;

public class MessageRevision {
    private final UUID revisionId;
    private final UUID messageId;
    private final int revisionNo;
    private final String content;
    private final LocalDateTime createdAt;

    public MessageRevision(UUID revisionId, UUID messageId, int revisionNo, String content) {
        this.revisionId = revisionId;
        this.messageId = messageId;
        this.revisionNo = revisionNo;
        this.content = content;
        this.createdAt = LocalDateTime.now();
    }

    public UUID getRevisionId() {
        return revisionId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public int getRevisionNo() {
        return revisionNo;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
