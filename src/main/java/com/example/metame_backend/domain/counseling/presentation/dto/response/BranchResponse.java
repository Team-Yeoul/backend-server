package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.domain.ChatBranch;

import java.time.LocalDateTime;
import java.util.UUID;

public record BranchResponse(
        UUID branchId,
        UUID sessionId,
        UUID parentBranchId,
        UUID forkMessageId,
        LocalDateTime createdAt
) {
    public static BranchResponse of(ChatBranch branch) {
        return new BranchResponse(
                branch.getBranchId(),
                branch.getSessionId(),
                branch.getParentBranchId(),
                branch.getForkMessageId(),
                branch.getCreatedAt()
        );
    }
}
