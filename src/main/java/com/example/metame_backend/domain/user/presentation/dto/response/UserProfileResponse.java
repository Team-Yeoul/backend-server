package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.user.presentation.dto.base.AccuracyLogDto;
import com.example.metame_backend.domain.user.presentation.dto.base.UserDto;
import com.example.metame_backend.domain.user.presentation.dto.base.UserProfileDto;

/**
 * API 스키마: UserProfileResponse (User_Aggregate/Response)
 */
public record UserProfileResponse(
        UserDto user,
        UserProfileDto profile,
        AccuracyLogDto latestAccuracy
) {
    public static UserProfileResponse of(UserDto user, UserProfileDto profile, AccuracyLogDto latestAccuracy) {
        return new UserProfileResponse(user, profile, latestAccuracy);
    }
}
