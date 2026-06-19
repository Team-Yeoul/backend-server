package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.AuthUseCase;
import com.example.metame_backend.domain.user.application.port.out.EmailPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.presentation.dto.request.LoginRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetConfirmRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.PasswordResetRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.SignUpRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import com.example.metame_backend.global.security.RedisKeyConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService implements AuthUseCase {

    private final UserRepositoryPort userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final StringRedisTemplate redisTemplate;
    private final EmailPort emailPort;

    @Override
    @Transactional
    public AuthResponse signUp(SignUpRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }

        // 만 14세 미만 가입 차단 (개인정보보호법 제22조)
        LocalDate birthDate = request.birthDate();
        if (birthDate.plusYears(14).isAfter(LocalDate.now())) {
            throw new BusinessException(ErrorCode.USER_UNDERAGE);
        }

        String passwordHash = passwordEncoder.encode(request.password());
        UserEntity user = request.toEntity(passwordHash);
        UserEntity savedUser = userRepository.save(user);

        String accessToken = jwtProvider.generateAccessToken(savedUser.getUserId(), savedUser.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(savedUser.getUserId());

        redisTemplate.opsForValue().set(
                RedisKeyConstants.REFRESH_TOKEN_PREFIX + savedUser.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        log.info("User signed up: userId={}, email={}", savedUser.getUserId(), savedUser.getEmail());
        return AuthResponse.of(accessToken, refreshToken, savedUser.getUserId(), savedUser.getRole().name());
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request) {
        UserEntity user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }

        String accessToken = jwtProvider.generateAccessToken(user.getUserId(), user.getRole().name());
        String refreshToken = jwtProvider.generateRefreshToken(user.getUserId());

        redisTemplate.opsForValue().set(
                RedisKeyConstants.REFRESH_TOKEN_PREFIX + user.getUserId(),
                refreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        log.info("User logged in: userId={}", user.getUserId());
        return AuthResponse.of(accessToken, refreshToken, user.getUserId(), user.getRole().name());
    }

    @Override
    @Transactional
    public AuthResponse refreshToken(String refreshToken) {
        if (!jwtProvider.validateToken(refreshToken) || !jwtProvider.isRefreshToken(refreshToken)) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }

        UUID userId = jwtProvider.getUserIdFromToken(refreshToken);

        String storedToken = redisTemplate.opsForValue().get(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId);
        if (storedToken == null || !storedToken.equals(refreshToken)) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        String accessToken = jwtProvider.generateAccessToken(user.getUserId(), user.getRole().name());
        String newRefreshToken = jwtProvider.generateRefreshToken(user.getUserId());

        redisTemplate.opsForValue().set(
                RedisKeyConstants.REFRESH_TOKEN_PREFIX + user.getUserId(),
                newRefreshToken,
                jwtProvider.getRefreshTokenExpiration(),
                TimeUnit.MILLISECONDS
        );

        return AuthResponse.of(accessToken, newRefreshToken, user.getUserId(), user.getRole().name());
    }

    @Override
    public void requestPasswordReset(PasswordResetRequest request) {
        // User Enumeration 방지 — 계정 존재 여부와 무관하게 동일 응답 반환
        Optional<UserEntity> userOpt = userRepository.findByEmail(request.email());
        if (userOpt.isEmpty()) {
            log.info("Password reset requested for non-existent email (suppressed)");
            return;
        }

        String otp = generateOtp();
        redisTemplate.opsForValue().set(
                RedisKeyConstants.PASSWORD_RESET_PREFIX + request.email(),
                otp,
                10,
                TimeUnit.MINUTES
        );

        emailPort.sendPasswordResetEmail(request.email(), otp);
        log.info("Password reset OTP issued for userId={}", userOpt.get().getUserId());
    }

    @Override
    @Transactional
    public void confirmPasswordReset(PasswordResetConfirmRequest request) {
        String storedOtp = redisTemplate.opsForValue().get(RedisKeyConstants.PASSWORD_RESET_PREFIX + request.email());
        if (storedOtp == null || !storedOtp.equals(request.code())) {
            throw new BusinessException(ErrorCode.AUTH_PASSWORD_RESET_TOKEN_INVALID);
        }

        UserEntity user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        user.updatePasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        redisTemplate.delete(RedisKeyConstants.PASSWORD_RESET_PREFIX + request.email());

        log.info("Password reset confirmed for userId={}", user.getUserId());
    }

    private String generateOtp() {
        return String.format("%06d", new SecureRandom().nextInt(1_000_000));
    }

    @Override
    public void logout(String accessToken, UUID userId) {
        redisTemplate.delete(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId);

        long remainingExpiration = jwtProvider.getRemainingExpiration(accessToken);
        if (remainingExpiration > 0) {
            redisTemplate.opsForValue().set(
                    RedisKeyConstants.BLACKLIST_PREFIX + accessToken,
                    "logout",
                    remainingExpiration,
                    TimeUnit.MILLISECONDS
            );
        }

        log.info("User logged out: userId={}", userId);
    }
}
