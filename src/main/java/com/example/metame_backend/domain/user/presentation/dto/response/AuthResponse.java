package com.example.metame_backend.domain.user.presentation.dto.response;

import java.util.UUID;

/**
 * API 스키마: AuthResponse (User_Aggregate/Response)
 */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        UUID userId,
        String role
) {
    public static AuthResponse of(String accessToken, String refreshToken, UUID userId, String role) {
        return new AuthResponse(accessToken, refreshToken, userId, role);
    }
}
