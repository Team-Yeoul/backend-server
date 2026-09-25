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
}
