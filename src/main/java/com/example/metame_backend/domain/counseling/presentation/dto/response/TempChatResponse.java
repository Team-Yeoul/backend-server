package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.domain.TempChatThread;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record TempChatResponse(
        UUID tempChatId,
        UUID sessionId,
        UUID sourceBranchId,
        UUID anchorMessageId,
        List<TurnResponse> turns,
        LocalDateTime createdAt
) {
    public record TurnResponse(String role, String content) {}

    public static TempChatResponse of(TempChatThread thread) {
        List<TurnResponse> turns = thread.turns().stream()
                .map(turn -> new TurnResponse(turn.role().name(), turn.content()))
                .toList();
        return new TempChatResponse(
                thread.tempChatId(),
                thread.sessionId(),
                thread.sourceBranchId(),
                thread.anchorMessageId(),
                turns,
                thread.createdAt()
        );
    }
}
