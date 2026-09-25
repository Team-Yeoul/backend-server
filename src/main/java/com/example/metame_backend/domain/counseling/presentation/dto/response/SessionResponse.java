package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.domain.ChatSession;

import java.time.LocalDateTime;
import java.util.UUID;

public record SessionResponse(
        UUID sessionId,
        UUID userId,
        String title,
        UUID activeBranchId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static SessionResponse of(ChatSession session) {
        return new SessionResponse(
                session.getSessionId(),
                session.getUserId(),
                session.getTitle(),
                session.getActiveBranchId(),
                session.getCreatedAt(),
                session.getUpdatedAt()
        );
    }
}
