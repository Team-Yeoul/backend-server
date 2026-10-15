package com.example.metame_backend.domain.counseling.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class ChatBranch {
    private final UUID branchId;
    private final UUID sessionId;
    private final UUID parentBranchId;
    private final UUID forkMessageId;
    private final LocalDateTime createdAt;
}
