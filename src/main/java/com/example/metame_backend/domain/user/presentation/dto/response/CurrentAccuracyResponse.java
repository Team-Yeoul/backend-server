package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.user.presentation.dto.base.AccuracyLogDto;

/**
 * API 스키마: CurrentAccuracyResponse (User_Aggregate/Response)
 */
public record CurrentAccuracyResponse(
        Integer accuracyPercent,
        AccuracyLogDto latestLog
) {
    public static CurrentAccuracyResponse of(Integer accuracyPercent, AccuracyLogDto latestLog) {
        return new CurrentAccuracyResponse(accuracyPercent, latestLog);
    }
}
