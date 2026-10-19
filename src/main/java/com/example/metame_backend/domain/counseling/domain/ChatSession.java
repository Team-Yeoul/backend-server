package com.example.metame_backend.domain.counseling.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class ChatSession {
    private final UUID sessionId;
    private final UUID userId;
    private final String title;
    private final UUID activeBranchId;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public ChatSession activateBranch(UUID branchId, LocalDateTime updatedAt) {
        return ChatSession.builder()
                .sessionId(this.sessionId)
                .userId(this.userId)
                .title(this.title)
                .activeBranchId(branchId)
                .createdAt(this.createdAt)
                .updatedAt(updatedAt)
                .build();
    }

    public ChatSession updateTitle(String newTitle, LocalDateTime updatedAt) {
        return ChatSession.builder()
                .sessionId(this.sessionId)
                .userId(this.userId)
                .title(newTitle)
                .activeBranchId(this.activeBranchId)
                .createdAt(this.createdAt)
                .updatedAt(updatedAt)
                .build();
    }
}
