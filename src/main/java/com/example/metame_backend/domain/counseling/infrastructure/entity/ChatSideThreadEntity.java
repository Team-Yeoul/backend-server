package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_chat_side_threads")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatSideThreadEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID sideThreadId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID branchId;

    @Column(columnDefinition = "uuid")
    private UUID anchorMessageId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public static ChatSideThreadEntity fromDomain(ChatSideThread domain) {
        return ChatSideThreadEntity.builder()
                .sideThreadId(domain.getSideThreadId())
                .sessionId(domain.getSessionId())
                .branchId(domain.getBranchId())
                .anchorMessageId(domain.getAnchorMessageId())
                .createdAt(domain.getCreatedAt())
                .build();
    }

    public ChatSideThread toDomain() {
        return ChatSideThread.builder()
                .sideThreadId(this.sideThreadId)
                .sessionId(this.sessionId)
                .branchId(this.branchId)
                .anchorMessageId(this.anchorMessageId)
                .createdAt(this.createdAt)
                .build();
    }
}
