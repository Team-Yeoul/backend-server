package com.example.metame_backend.domain.counseling.infrastructure.persistence;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.LocalDateTime;

@Entity
@Table(name = "ai_chat_message_revisions")
public class MessageRevisionEntity {
    @Id
    @Column(columnDefinition = "uuid")
    private UUID revisionId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID messageId;

    @Column(nullable = false)
    private int revisionNo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public MessageRevisionEntity() {}

    public MessageRevisionEntity(UUID revisionId, UUID messageId, int revisionNo, String content) {
        this.revisionId = revisionId;
        this.messageId = messageId;
        this.revisionNo = revisionNo;
        this.content = content;
    }

    public UUID getRevisionId() {
        return revisionId;
    }

    public void setRevisionId(UUID revisionId) {
        this.revisionId = revisionId;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public void setMessageId(UUID messageId) {
        this.messageId = messageId;
    }

    public int getRevisionNo() {
        return revisionNo;
    }

    public void setRevisionNo(int revisionNo) {
        this.revisionNo = revisionNo;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
