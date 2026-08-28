package com.example.metame_backend.domain.objective.presentation.dto.base;

import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;

import java.time.LocalDateTime;
import java.util.UUID;

public record ObjectiveMirrorDto(
        UUID mirrorId,
        UUID userId,
        UUID recordId,
        String originalEmotion,
        String objectiveFact,
        LocalDateTime createdAt
) {
    public static ObjectiveMirrorDto from(ObjectiveMirror mirror) {
        return new ObjectiveMirrorDto(
                mirror.getMirrorId(),
                mirror.getUserId(),
                mirror.getRecordId(),
                mirror.getOriginalEmotion(),
                mirror.getObjectiveFact(),
                mirror.getCreatedAt()
        );
    }
}
