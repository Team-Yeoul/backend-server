package com.example.metame_backend.domain.user.presentation.dto.response;

/**
 * API 스키마: OnboardingResultResponse (User_Aggregate/Response)
 */
public record OnboardingResultResponse(
        Integer accuracyPercent,
        String aiFirstSentence
) {
    public static OnboardingResultResponse of(Integer accuracyPercent, String aiFirstSentence) {
        return new OnboardingResultResponse(accuracyPercent, aiFirstSentence);
    }
}
