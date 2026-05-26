package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.UserUseCase;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserNotificationSettingsEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.domain.user.presentation.dto.base.AccuracyLogDto;
import com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto;
import com.example.metame_backend.domain.user.presentation.dto.base.UserDto;
import com.example.metame_backend.domain.user.presentation.dto.base.UserProfileDto;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateAccountRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.*;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final NicknameRepositoryPort nicknameRepository;
    private final NotificationSettingsRepositoryPort notificationSettingsRepository;
    private final StringRedisTemplate redisTemplate;
    private final JwtProvider jwtProvider;

    @Override
    public UserProfileResponse getMyProfile(UUID userId) {
        UserEntity user = findUserById(userId);
        UserProfileEntity profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));
        AccuracyLogEntity latestAccuracy = accuracyLogRepository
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
        UserEntity user = findUserById(userId);

        // 다른 사용자가 이미 사용 중인 이메일인지만 확인 (자신의 현재 이메일은 허용)
        if (!user.getEmail().equalsIgnoreCase(request.email())
                && userRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }

        user.updateEmail(request.email());
        return AccountResponse.of(UserDto.from(user));
    }

    @Override
    @Transactional
    public void deleteMyAccount(UUID userId, String accessToken) {
        UserEntity user = findUserById(userId);

        // Redis: RT 삭제 + AT 블랙리스트 등록
        try {
            redisTemplate.delete("RT:" + userId);
            if (accessToken != null) {
                long remaining = jwtProvider.getRemainingExpiration(accessToken);
                if (remaining > 0) {
                    redisTemplate.opsForValue().set("BL:" + accessToken, "deleted", remaining, TimeUnit.MILLISECONDS);
                }
            }
        } catch (Exception e) {
            log.warn("Redis unavailable during account deletion, proceeding anyway: {}", e.getMessage());
        }

        userProfileRepository.deleteByUserId(userId);
        accuracyLogRepository.deleteByUserId(userId);
        nicknameRepository.deleteByUserId(userId);
        notificationSettingsRepository.deleteById(userId);
        userRepository.delete(user);

        log.info("User account deleted: userId={}", userId);
    }

    @Override
    public TermsResponse getTerms() {
        return TermsResponse.defaultTerms();
    }

    @Override
    public CurrentAccuracyResponse getMyAccuracy(UUID userId) {
        AccuracyLogEntity latestLog = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);
        return CurrentAccuracyResponse.of(
                latestLog != null ? latestLog.getAccuracyPercent() : 0,
                latestLog != null ? AccuracyLogDto.from(latestLog) : null
        );
    }

    @Override
    public NotificationSettingDto getNotificationSettings(UUID userId) {
        findUserById(userId);
        UserNotificationSettingsEntity settings = notificationSettingsRepository
                .findById(userId)
                .orElseGet(() -> UserNotificationSettingsEntity.defaultFor(userId));
        return new NotificationSettingDto(
                settings.isDailyQuestionEnabled(),
                settings.isReportEnabled(),
                settings.isMarketingEnabled()
        );
    }

    @Override
    @Transactional
    public NotificationSettingDto updateNotificationSettings(UUID userId, NotificationSettingDto request) {
        findUserById(userId);
        UserNotificationSettingsEntity settings = notificationSettingsRepository
                .findById(userId)
                .orElseGet(() -> UserNotificationSettingsEntity.defaultFor(userId));

        settings.update(
                request.dailyQuestionEnabled() != null ? request.dailyQuestionEnabled() : settings.isDailyQuestionEnabled(),
                request.reportEnabled() != null ? request.reportEnabled() : settings.isReportEnabled(),
                request.marketingEnabled() != null ? request.marketingEnabled() : settings.isMarketingEnabled()
        );
        notificationSettingsRepository.save(settings);

        return new NotificationSettingDto(
                settings.isDailyQuestionEnabled(),
                settings.isReportEnabled(),
                settings.isMarketingEnabled()
        );
    }

    private UserEntity findUserById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
