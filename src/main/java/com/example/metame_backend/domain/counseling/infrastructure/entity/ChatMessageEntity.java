package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_chat_messages")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatMessageEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID messageId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID branchId;

    @Column(columnDefinition = "uuid")
    private UUID sideThreadId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChatRole role;

    @Column(columnDefinition = "uuid")
    private UUID activeRevisionId;

    @Column(columnDefinition = "uuid")
    private UUID selectedGenerationId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ChatMessage toDomain() {
        return ChatMessage.builder()
                .messageId(this.messageId)
                .sessionId(this.sessionId)
                .branchId(this.branchId)
                .sideThreadId(this.sideThreadId)
                .role(this.role)
                .activeRevisionId(this.activeRevisionId)
                .selectedGenerationId(this.selectedGenerationId)
                .createdAt(this.createdAt)
                .build();
    }

    public static ChatMessageEntity fromDomain(ChatMessage domain) {
        return ChatMessageEntity.builder()
                .messageId(domain.getMessageId())
                .sessionId(domain.getSessionId())
                .branchId(domain.getBranchId())
                .sideThreadId(domain.getSideThreadId())
                .role(domain.getRole())
                .activeRevisionId(domain.getActiveRevisionId())
                .selectedGenerationId(domain.getSelectedGenerationId())
                .createdAt(domain.getCreatedAt())
                .build();
    }
}
