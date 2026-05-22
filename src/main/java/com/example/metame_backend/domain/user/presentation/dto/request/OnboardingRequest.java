package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * API 스키마: OnboardingRequest (User_Aggregate/Request)
 */
public record OnboardingRequest(
        @NotBlank @Size(min = 1, max = 200)
        String myOneSentence,

        @NotBlank @Size(min = 1, max = 200)
        String selfStrength,

        @NotBlank @Size(min = 1, max = 200)
        String othersFeedback,

        @NotBlank @Size(min = 1, max = 200)
        String favoriteThing
) {
    public UserProfileEntity toEntity(UUID userId) {
        return UserProfileEntity.builder()
                .userId(userId)
                .userFirstSentence(myOneSentence)
                .selfStrength(selfStrength)
                .othersFeedback(othersFeedback)
                .favoriteThing(favoriteThing)
                .build();
    }
}
