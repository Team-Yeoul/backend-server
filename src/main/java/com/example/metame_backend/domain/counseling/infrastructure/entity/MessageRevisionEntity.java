package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_chat_message_revisions")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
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
    private LocalDateTime createdAt;

    public MessageRevision toDomain() {
        return MessageRevision.builder()
                .revisionId(this.revisionId)
                .messageId(this.messageId)
                .revisionNo(this.revisionNo)
                .content(this.content)
                .createdAt(this.createdAt)
                .build();
    }

    public static MessageRevisionEntity fromDomain(MessageRevision domain) {
        return MessageRevisionEntity.builder()
                .revisionId(domain.getRevisionId())
                .messageId(domain.getMessageId())
                .revisionNo(domain.getRevisionNo())
                .content(domain.getContent())
                .createdAt(domain.getCreatedAt())
                .build();
    }
}
