package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.UserProfile;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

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
    public UserProfile toDomain(UUID userId) {
        return UserProfile.builder()
                .userId(userId)
                .userFirstSentence(myOneSentence)
                .selfStrength(selfStrength)
                .othersFeedback(othersFeedback)
                .favoriteThing(favoriteThing)
                .build();
    }
}
