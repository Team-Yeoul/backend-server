package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.application.port.in.UserUseCase;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.presentation.dto.base.AccuracyLogDto;
import com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto;
import com.example.metame_backend.domain.user.presentation.dto.base.UserDto;
import com.example.metame_backend.domain.user.presentation.dto.base.UserProfileDto;
import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateAccountRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.*;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import com.example.metame_backend.global.security.RedisKeyConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService implements UserUseCase {

    private final UserRepositoryPort userRepository;
    private final UserProfileRepositoryPort userProfileRepository;
    private final AccuracyLogRepositoryPort accuracyLogRepository;
    private final NotificationSettingsRepositoryPort notificationSettingsRepository;
    private final StringRedisTemplate redisTemplate;
    private final JwtProvider jwtProvider;
    private final ConsentUseCase consentUseCase;

    @Override
    public UserProfileResponse getMyProfile(UUID userId) {
        User user = findUserById(userId);
        var profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));
        AccuracyLog latestAccuracy = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);

        return UserProfileResponse.of(
                UserDto.from(user),
                UserProfileDto.from(profile),
                latestAccuracy != null ? AccuracyLogDto.from(latestAccuracy) : null
        );
    }

    @Override
    public AccountResponse getMyAccount(UUID userId) {
        return AccountResponse.of(UserDto.from(findUserById(userId)));
    }

    @Override
    @Transactional
    public AccountResponse updateMyAccount(UUID userId, UpdateAccountRequest request) {
        User user = findUserById(userId);
        if (request.email() != null && !user.getEmail().equalsIgnoreCase(request.email())
                && userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }
        User changed = request.email() == null ? user : user.withEmail(request.email());
        if (request.username() != null) changed = changed.withUsername(request.username().strip());
        User updated = userRepository.save(changed);
        return AccountResponse.of(UserDto.from(updated));
    }

    @Override
    @Transactional
    public void deleteMyAccount(UUID userId, String accessToken, boolean fastDelete) {
        User user = findUserById(userId);

        try {
            redisTemplate.delete(RedisKeyConstants.REFRESH_TOKEN_PREFIX + userId);
            if (accessToken != null) {
                long remaining = jwtProvider.getRemainingExpiration(accessToken);
                if (remaining > 0) {
                    redisTemplate.opsForValue().set(
                            RedisKeyConstants.BLACKLIST_PREFIX + accessToken,
                            "deleted", remaining, TimeUnit.MILLISECONDS);
                }
            }
        } catch (Exception e) {
            log.warn("Redis unavailable during account deletion, proceeding anyway: {}", e.getMessage());
        }

        // 탈퇴 즉시 데이터가 삭제되지는 않음 — 접근만 차단하고, 실제 데이터 완전 삭제는
        // AccountPurgeScheduler가 보관 기간(빠른 삭제 30일 / 일반 삭제 120일) 경과 후 배치로 처리한다
        userRepository.save(user.requestWithdrawal(fastDelete));

        log.info("Account withdrawal requested: userId={}, fastDelete={}", userId, fastDelete);
    }

    @Override
    public TermsResponse getTerms() {
        return TermsResponse.defaultTerms();
    }

    @Override
    public CurrentAccuracyResponse getMyAccuracy(UUID userId) {
        AccuracyLog latestLog = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);
        return CurrentAccuracyResponse.of(
                latestLog != null ? latestLog.getAccuracyPercent() : BigDecimal.ZERO,
                latestLog != null ? AccuracyLogDto.from(latestLog) : null
        );
    }

    @Override
    public NotificationSettingDto getMyNotificationSettings(UUID userId) {
        NotificationSettings settings = notificationSettingsRepository.findByUserId(userId)
                .orElseGet(() -> NotificationSettings.defaultFor(userId));
        return NotificationSettingDto.from(settings);
    }

    @Override
    @Transactional
    public NotificationSettingDto updateMyNotificationSettings(UUID userId, UpdateNotificationSettingsRequest request) {
        // 잠금을 잡고 읽어야 previousMarketing 비교와 동의 기록이 같은 값을 기준으로 한다.
        NotificationSettings settings = notificationSettingsRepository.findByUserIdForUpdate(userId)
                .orElseGet(() -> NotificationSettings.defaultFor(userId));
        boolean previousMarketing = settings.isMarketingConsent();
        NotificationSettings updated = settings.update(
                request.pushEnabled(), request.dailyQuestionTime(), request.timezone(), request.marketingConsent());
        NotificationSettings saved = notificationSettingsRepository.save(updated);
        // 마케팅 동의 값이 실제로 바뀔 때만 동의 경로로 기록한다. 알림 설정만 바꾸는 요청이
        // 오래된 약관 버전의 마케팅 동의를 현재 버전으로 갱신하지 않도록 하기 위해서다.
        if (previousMarketing != request.marketingConsent()) {
            consentUseCase.updateMyConsents(userId,
                    List.of(new ConsentAgreement(ConsentType.MARKETING, request.marketingConsent())));
        }
        return NotificationSettingDto.from(saved);
    }

    private User findUserById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
