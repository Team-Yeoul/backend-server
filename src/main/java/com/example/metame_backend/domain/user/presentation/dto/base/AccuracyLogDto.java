package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record AccuracyLogDto(
        UUID logId,
        UUID userId,
        BigDecimal accuracyPercent,
        Double xpDelta,
        Double maeDelta,
        String scoreBasis,
        LocalDateTime createdAt
) {
    public static AccuracyLogDto from(AccuracyLogEntity entity) {
        return new AccuracyLogDto(
                entity.getLogId(),
                entity.getUserId(),
                entity.getAccuracyPercent(),
                entity.getXpDelta(),
                entity.getMaeDelta(),
                entity.getScoreBasis().name(),
                entity.getCreatedAt()
        );
    }
}
