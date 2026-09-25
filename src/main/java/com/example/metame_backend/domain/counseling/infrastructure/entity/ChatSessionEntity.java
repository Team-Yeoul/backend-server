package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.ChatSession;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_chat_sessions")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatSessionEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID sessionId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID userId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "uuid")
    private UUID activeBranchId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public ChatSession toDomain() {
        return ChatSession.builder()
                .sessionId(this.sessionId)
                .userId(this.userId)
                .title(this.title)
                .activeBranchId(this.activeBranchId)
                .createdAt(this.createdAt)
                .updatedAt(this.updatedAt)
                .build();
    }

    public static ChatSessionEntity fromDomain(ChatSession domain) {
        return ChatSessionEntity.builder()
                .sessionId(domain.getSessionId())
                .userId(domain.getUserId())
                .title(domain.getTitle())
                .activeBranchId(domain.getActiveBranchId())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }
}
