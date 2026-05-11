package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * API 스키마: PasswordResetRequest (User_Aggregate/Request)
 */
public record PasswordResetRequest(
        @NotBlank @Email
        String email
) {
}
