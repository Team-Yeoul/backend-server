package com.example.metame_backend.domain.user.presentation.dto.response;

import java.util.UUID;

/**
 * API 스키마: AuthResponse (User_Aggregate/Response)
 */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        UUID userId,
        String role,
        // 이번 요청으로 새로 가입한 계정인지. 클라이언트가 온보딩 결과를 조회하지 않고 바로 온보딩으로 보낼 때 쓴다.
        boolean isNewUser
) {
    public static AuthResponse of(String accessToken, String refreshToken, UUID userId, String role) {
        return of(accessToken, refreshToken, userId, role, false);
    }

    public static AuthResponse of(String accessToken, String refreshToken, UUID userId, String role, boolean isNewUser) {
        return new AuthResponse(accessToken, refreshToken, userId, role, isNewUser);
    }
}
