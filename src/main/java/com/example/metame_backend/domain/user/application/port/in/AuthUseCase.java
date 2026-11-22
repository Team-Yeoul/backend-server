package com.example.metame_backend.domain.user.application.port.in;

import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.request.LoginRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetConfirmRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetVerifyRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.SignUpRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;

import java.util.List;

/**
 * 인증 관련 유스케이스 (인바운드 포트)
 */
public interface AuthUseCase {

    AuthResponse signUp(SignUpRequest request);

    AuthResponse login(LoginRequest request);

    default AuthResponse googleLogin(String idToken) {
        return googleLogin(idToken, null);
    }

    AuthResponse googleLogin(String idToken, List<ConsentAgreement> consents);

    AuthResponse refreshToken(String refreshToken);

    void requestPasswordReset(PasswordResetRequest request);

    void verifyPasswordResetCode(PasswordResetVerifyRequest request);

    void confirmPasswordReset(PasswordResetConfirmRequest request);

    void logout(String accessToken, java.util.UUID userId);
}
