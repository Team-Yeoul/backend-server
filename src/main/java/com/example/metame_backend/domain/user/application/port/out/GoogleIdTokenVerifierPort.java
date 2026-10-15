package com.example.metame_backend.domain.user.application.port.out;

/**
 * Google ID Token을 검증하고 신원 정보를 꺼낸다.
 * 유효하지 않은 토큰이면 BusinessException을 던진다.
 */
public interface GoogleIdTokenVerifierPort {

    GoogleIdentity verify(String idToken);

    record GoogleIdentity(String sub, String email, String name) {
    }
}
