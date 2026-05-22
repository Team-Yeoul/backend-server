package com.example.metame_backend.domain.user.presentation.dto.response;

/**
 * API 스키마: TermsResponse (User_Aggregate/Response)
 */
public record TermsResponse(
        String privacyPolicyUrl,
        String termsUrl,
        String version
) {
    public static TermsResponse defaultTerms() {
        return new TermsResponse(
                "https://metame.example.com/privacy",
                "https://metame.example.com/terms",
                "2026.05.10"
        );
    }
}
