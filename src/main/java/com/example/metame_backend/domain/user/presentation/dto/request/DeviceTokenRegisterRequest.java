package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeviceTokenRegisterRequest(
        @NotBlank
        @Size(max = 255)
        String token,

        @NotBlank
        @Pattern(regexp = "IOS|ANDROID|WEB")
        String platform
) {
}
