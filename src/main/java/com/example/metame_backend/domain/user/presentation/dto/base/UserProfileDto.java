package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;

import java.util.UUID;

/**
 * API 스키마: UserProfile (User_Aggregate/Base)
 * Day0 온보딩 프로필 DTO
 */
public record UserProfileDto(
        UUID profileId,
        UUID userId,
        String selfStrength,
        String othersFeedback,
        String favoriteThing,
        String aiFirstSentence
) {
    public static UserProfileDto from(UserProfileEntity entity) {
        return new UserProfileDto(
                entity.getProfileId(),
                entity.getUserId(),
                entity.getSelfStrength(),
                entity.getOthersFeedback(),
                entity.getFavoriteThing(),
                entity.getAiFirstSentence()
        );
    }
}
