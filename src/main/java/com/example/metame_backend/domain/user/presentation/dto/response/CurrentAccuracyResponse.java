package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.user.presentation.dto.base.AccuracyLogDto;

import java.math.BigDecimal;

/**
 * API 스키마: CurrentAccuracyResponse (User_Aggregate/Response)
 */
public record CurrentAccuracyResponse(
        BigDecimal accuracyPercent,
        AccuracyLogDto latestLog
) {
    public static CurrentAccuracyResponse of(BigDecimal accuracyPercent, AccuracyLogDto latestLog) {
        return new CurrentAccuracyResponse(accuracyPercent, latestLog);
    }
}
