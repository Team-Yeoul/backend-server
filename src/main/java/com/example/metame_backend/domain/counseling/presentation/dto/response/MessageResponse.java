package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;

import java.time.LocalDateTime;
import java.util.UUID;

public record MessageResponse(
        UUID messageId,
        UUID sessionId,
        UUID branchId,
        String role,
        String content,
        UUID activeRevisionId,
        UUID selectedGenerationId,
        LocalDateTime createdAt
) {
    public static MessageResponse of(ChatMessageResult result) {
        var message = result.message();
        return new MessageResponse(
                message.getMessageId(),
                message.getSessionId(),
                message.getBranchId(),
                message.getRole().name(),
                result.content(),
                message.getActiveRevisionId(),
                message.getSelectedGenerationId(),
                message.getCreatedAt()
        );
    }
}
