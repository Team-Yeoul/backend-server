package com.example.metame_backend.domain.counseling.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class ChatSideThread {
    private final UUID sideThreadId;
    private final UUID sessionId;
    private final UUID branchId;
    private final UUID anchorMessageId;
    private final LocalDateTime createdAt;
}
