package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.NotNull;

public record UpdateNotificationSettingsRequest(
        @NotNull
        Boolean dailyQuestionEnabled,

        @NotNull
        Boolean reportEnabled,

        @NotNull
        Boolean marketingEnabled
) {
}
