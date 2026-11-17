package com.example.metame_backend.domain.user.presentation.dto.response;

/**
 * API 스키마: TermsResponse (User_Aggregate/Response)
 */
public record TermsResponse(
        String privacyPolicyUrl,
        String termsUrl,
        String version
) {
    /** 현재 약관 버전. 동의 기록의 terms_version에도 같은 값을 쓴다. */
    public static final String CURRENT_VERSION = "2026.05.10";

    public static TermsResponse defaultTerms() {
        return new TermsResponse(
                "https://metame.example.com/privacy",
                "https://metame.example.com/terms",
                CURRENT_VERSION
        );
    }
}
