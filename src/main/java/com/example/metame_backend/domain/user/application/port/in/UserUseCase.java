package com.example.metame_backend.domain.user.application.port.in;

import com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateAccountRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.*;

import java.util.UUID;

/**
 * 사용자 프로필/계정 관련 유스케이스 (인바운드 포트)
 */
public interface UserUseCase {

    UserProfileResponse getMyProfile(UUID userId);

    AccountResponse getMyAccount(UUID userId);

    AccountResponse updateMyAccount(UUID userId, UpdateAccountRequest request);

    void deleteMyAccount(UUID userId, String accessToken);

    TermsResponse getTerms();

    CurrentAccuracyResponse getMyAccuracy(UUID userId);

    NotificationSettingDto getNotificationSettings(UUID userId);

    NotificationSettingDto updateNotificationSettings(UUID userId, NotificationSettingDto request);
}
