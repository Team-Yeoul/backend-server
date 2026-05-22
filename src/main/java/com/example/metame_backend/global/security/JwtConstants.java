package com.example.metame_backend.global.security;

/**
 * JWT 관련 공통 상수 — AuthorizationFilter, AuthController 등 여러 곳에서 재사용
 */
public final class JwtConstants {

    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";

    private JwtConstants() {}
}
