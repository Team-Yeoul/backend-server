package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.global.validation.ValidTimeZone;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record UpdateNotificationSettingsRequest(
        @NotNull
        Boolean pushEnabled,

        @NotNull
        @JsonFormat(pattern = "HH:mm")
        LocalTime dailyQuestionTime,

        @NotBlank
        @ValidTimeZone
        String timezone,

        @NotNull
        Boolean marketingConsent
) {
}
