package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.domain.ChatSideThread;

import java.time.LocalDateTime;
import java.util.UUID;

public record SideThreadResponse(
        UUID sideThreadId,
        UUID sessionId,
        UUID branchId,
        UUID anchorMessageId,
        LocalDateTime createdAt
) {
    public static SideThreadResponse of(ChatSideThread sideThread) {
        return new SideThreadResponse(
                sideThread.getSideThreadId(),
                sideThread.getSessionId(),
                sideThread.getBranchId(),
                sideThread.getAnchorMessageId(),
                sideThread.getCreatedAt()
        );
    }
}
