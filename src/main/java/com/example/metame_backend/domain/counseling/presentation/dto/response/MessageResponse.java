package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.domain.ChatMessage;

import java.time.LocalDateTime;
import java.util.UUID;

public record MessageResponse(
        UUID messageId,
        UUID sessionId,
        UUID branchId,
        String role,
        UUID activeRevisionId,
        UUID selectedGenerationId,
        LocalDateTime createdAt
) {
    public static MessageResponse of(ChatMessage message) {
        return new MessageResponse(
                message.getMessageId(),
                message.getSessionId(),
                message.getBranchId(),
                message.getRole().name(),
                message.getActiveRevisionId(),
                message.getSelectedGenerationId(),
                message.getCreatedAt()
        );
    }
}
