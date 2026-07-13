package com.example.metame_backend.domain.user.presentation.dto.response;

import java.math.BigDecimal;

/**
 * API 스키마: OnboardingResultResponse (User_Aggregate/Response)
 */
public record OnboardingResultResponse(
        BigDecimal accuracyPercent,
        String aiFirstSentence
) {
    public static OnboardingResultResponse of(BigDecimal accuracyPercent, String aiFirstSentence) {
        return new OnboardingResultResponse(accuracyPercent, aiFirstSentence);
    }
}
