package com.example.metame_backend.domain.objective.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class ObjectiveMirror {

    private final UUID mirrorId;
    private final UUID userId;
    private final UUID recordId;
    private final String originalEmotion;
    private final String objectiveFact;
    private final LocalDateTime createdAt;
}
