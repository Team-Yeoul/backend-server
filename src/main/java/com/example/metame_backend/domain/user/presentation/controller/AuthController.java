package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.AuthUseCase;
import com.example.metame_backend.domain.user.presentation.dto.request.GoogleLinkRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.GoogleLoginRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.LoginRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetConfirmRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetVerifyRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.SignUpRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;
import com.example.metame_backend.global.dto.MessageResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthUseCase authUseCase;

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signUp(@Valid @RequestBody SignUpRequest request) {
        AuthResponse response = authUseCase.signUp(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authUseCase.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/google")
    public ResponseEntity<AuthResponse> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        return ResponseEntity.ok(authUseCase.googleLogin(request.idToken(), request.consents()));
    }

    @PostMapping("/google/link")
    public ResponseEntity<AuthResponse> linkGoogle(@Valid @RequestBody GoogleLinkRequest request) {
        return ResponseEntity.ok(authUseCase.linkGoogleWithPassword(request.idToken(), request.password()));
    }

    @PostMapping("/token/refresh")
    public ResponseEntity<AuthResponse> refreshToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (!StringUtils.hasText(bearer) || !bearer.startsWith("Bearer ")) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }
        AuthResponse response = authUseCase.refreshToken(bearer.substring(7));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/password-reset")
    public ResponseEntity<MessageResponse> requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        authUseCase.requestPasswordReset(request);
        return ResponseEntity.ok(MessageResponse.success());
    }

    @PostMapping("/password-reset/verify")
    public ResponseEntity<MessageResponse> verifyPasswordReset(@Valid @RequestBody PasswordResetVerifyRequest request) {
        authUseCase.verifyPasswordResetCode(request);
        return ResponseEntity.ok(MessageResponse.success());
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<MessageResponse> confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        authUseCase.confirmPasswordReset(request);
        return ResponseEntity.ok(MessageResponse.success());
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(HttpServletRequest request,
                                                  @AuthenticationPrincipal CustomUserDetails userDetails) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            String token = bearerToken.substring(7);
            authUseCase.logout(token, userDetails.getUserId());
        }
        return ResponseEntity.ok(MessageResponse.success());
    }

}
