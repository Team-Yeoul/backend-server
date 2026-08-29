package com.example.metame_backend.domain.user.application.port.in;

import com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateAccountRequest;
import com.example.metame_backend.domain.user.presentation.dto.request.UpdateNotificationSettingsRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.*;

import java.util.UUID;

public interface UserUseCase {

    UserProfileResponse getMyProfile(UUID userId);

    AccountResponse getMyAccount(UUID userId);

    AccountResponse updateMyAccount(UUID userId, UpdateAccountRequest request);

    void deleteMyAccount(UUID userId, String accessToken, boolean fastDelete);

    TermsResponse getTerms();

    CurrentAccuracyResponse getMyAccuracy(UUID userId);

    NotificationSettingDto getMyNotificationSettings(UUID userId);

    NotificationSettingDto updateMyNotificationSettings(UUID userId, UpdateNotificationSettingsRequest request);
}
