package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API 스키마: RefreshTokenRequest (User_Aggregate/Request)
 */
public record RefreshTokenRequest(
        @NotBlank @Size(min = 20, max = 4096)
        String refreshToken
) {
}
