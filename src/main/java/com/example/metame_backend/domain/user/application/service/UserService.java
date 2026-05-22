package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.UserUseCase;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService implements UserUseCase {

    private final UserRepositoryPort userRepository;
    private final UserProfileRepositoryPort userProfileRepository;
    private final AccuracyLogRepositoryPort accuracyLogRepository;
    private final NotificationSettingsRepositoryPort notificationSettingsRepository;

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
        UserEntity user = findUserById(userId);
        return AccountResponse.of(UserDto.from(user));
    }

    @Override
    @Transactional
    public AccountResponse updateMyAccount(UUID userId, UpdateAccountRequest request) {
        UserEntity user = findUserById(userId);

        if (request.email() != null && !request.email().isBlank()) {
            if (userRepository.existsByEmail(request.email())) {
                throw new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
            }
            user.updateEmail(request.email());
        }

        return AccountResponse.of(UserDto.from(user));
    }

    @Override
    @Transactional
    public void deleteMyAccount(UUID userId) {
        UserEntity user = findUserById(userId);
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
