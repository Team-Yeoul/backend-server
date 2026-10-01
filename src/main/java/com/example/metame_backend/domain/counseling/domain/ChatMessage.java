package com.example.metame_backend.domain.counseling.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
public class ChatMessage {
    private final UUID messageId;
    private final UUID sessionId;
    private final UUID branchId;
    private final UUID sideThreadId;
    private final ChatRole role;
    private final UUID activeRevisionId;
    private final UUID selectedGenerationId;
    private final LocalDateTime createdAt;
}
