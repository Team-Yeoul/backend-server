package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.AuthUseCase;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.infrastructure.repository.JpaUserRepository;
import com.example.metame_backend.domain.user.presentation.dto.request.*;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService implements AuthUseCase {

    private final JpaUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final StringRedisTemplate redisTemplate;

    @Override
    @Transactional
    public AuthResponse signUp(SignUpRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }

        String passwordHash = passwordEncoder.encode(request.password());
        UserEntity user = request.toEntity(passwordHash);
        UserEntity savedUser = userRepository.save(user);

        String accessToken = jwtProvider.generateAccessToken(savedUser.getUserId(), savedUser.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(savedUser.getUserId());

        // Save refresh token to Redis
        redisTemplate.opsForValue().set(
                "RT:" + savedUser.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        log.info("User signed up: userId={}, email={}", savedUser.getUserId(), savedUser.getEmail());

        return AuthResponse.of(accessToken, refreshToken, savedUser.getUserId(), savedUser.getRole().name());
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        UserEntity user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }

        String accessToken = jwtProvider.generateAccessToken(user.getUserId(), user.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(user.getUserId());

        // Save refresh token to Redis
        redisTemplate.opsForValue().set(
                "RT:" + user.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        log.info("User logged in: userId={}", user.getUserId());

        return AuthResponse.of(accessToken, refreshToken, user.getUserId(), user.getRole().name());
    }

    @Override
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        if (!jwtProvider.validateToken(request.refreshToken())) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }

        UUID userId = jwtProvider.getUserIdFromToken(request.refreshToken());
        
        // Validate against Redis
        String storedToken = redisTemplate.opsForValue().get("RT:" + userId);
        if (storedToken == null || !storedToken.equals(request.refreshToken())) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }
        
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        String accessToken = jwtProvider.generateAccessToken(user.getUserId(), user.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(user.getUserId());

        // Update refresh token in Redis
        redisTemplate.opsForValue().set(
                "RT:" + user.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        return AuthResponse.of(accessToken, refreshToken, user.getUserId(), user.getRole().name());
    }

    @Override
    public void requestPasswordReset(PasswordResetRequest request) {
        UserEntity user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
                
        // Generate reset token and save to Redis (expires in 15 minutes)
        String resetToken = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(
                "PR:" + resetToken,
                user.getUserId().toString(),
                15,
                TimeUnit.MINUTES
        );
        
        // TODO: 실제 이메일 발송 연동
        log.info("Password reset requested for email={}. Reset Token: {}", request.email(), resetToken);
    }

    @Override
    @Transactional
    public void confirmPasswordReset(PasswordResetConfirmRequest request) {
        // Validate reset token from Redis
        String userIdStr = redisTemplate.opsForValue().get("PR:" + request.resetToken());
        if (userIdStr == null) {
            throw new BusinessException(ErrorCode.AUTH_PASSWORD_RESET_TOKEN_INVALID, "유효하지 않거나 만료된 비밀번호 재설정 토큰입니다.");
        }
        
        UUID userId = UUID.fromString(userIdStr);
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
                
        String passwordHash = passwordEncoder.encode(request.newPassword());
        user.updatePasswordHash(passwordHash);
        userRepository.save(user);
        
        // Delete token after use
        redisTemplate.delete("PR:" + request.resetToken());
        
        log.info("Password reset confirmed for userId={}", userId);
    }

    @Override
    public void logout(String accessToken, UUID userId) {
        // Delete refresh token from Redis
        redisTemplate.delete("RT:" + userId);

        // Add access token to blacklist with its remaining expiration time
        long remainingExpiration = jwtProvider.getRemainingExpiration(accessToken);
        if (remainingExpiration > 0) {
            redisTemplate.opsForValue().set(
                    "BL:" + accessToken,
                    "logout",
                    remainingExpiration,
                    TimeUnit.MILLISECONDS
            );
        }
        
        log.info("User logged out: userId={}", userId);
    }
}
