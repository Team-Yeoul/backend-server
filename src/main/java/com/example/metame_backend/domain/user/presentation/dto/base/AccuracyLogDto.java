package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.domain.AccuracyLog;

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
    public static AccuracyLogDto from(AccuracyLog accuracyLog) {
        return new AccuracyLogDto(
                accuracyLog.getLogId(),
                accuracyLog.getUserId(),
                accuracyLog.getAccuracyPercent(),
                accuracyLog.getXpDelta(),
                accuracyLog.getMaeDelta(),
                accuracyLog.getScoreBasis().name(),
                accuracyLog.getCreatedAt()
        );
    }
}
