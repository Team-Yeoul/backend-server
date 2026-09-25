package com.example.metame_backend.domain.counseling.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class MessageGeneration {
    private final UUID generationId;
    private final UUID messageId;
    private final int generationNo;
    private final String content;
    private final boolean isSelected;
    private final LocalDateTime createdAt;
}
