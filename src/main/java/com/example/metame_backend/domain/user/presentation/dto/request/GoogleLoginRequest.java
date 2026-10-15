package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * API 스키마: GoogleLoginRequest (User_Aggregate/Request)
 */
public record GoogleLoginRequest(
        @NotBlank
        String idToken
) {
}
