package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.domain.UserProfile;

import java.util.UUID;

public record UserProfileDto(
        UUID profileId,
        UUID userId,
        String selfStrength,
        String othersFeedback,
        String favoriteThing,
        String aiFirstSentence
) {
    public static UserProfileDto from(UserProfile profile) {
        return new UserProfileDto(
                profile.getProfileId(),
                profile.getUserId(),
                profile.getSelfStrength(),
                profile.getOthersFeedback(),
                profile.getFavoriteThing(),
                profile.getAiFirstSentence()
        );
    }
}
