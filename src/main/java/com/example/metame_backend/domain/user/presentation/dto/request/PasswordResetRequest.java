package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API 스키마: PasswordResetRequest (User_Aggregate/Request)
 */
public record PasswordResetRequest(
        @NotBlank @Email
        @Size(max = 255)
        String email
) {
}
