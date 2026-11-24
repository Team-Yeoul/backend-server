package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API 스키마: PasswordResetConfirmRequest (User_Aggregate/Request)
 */
public record PasswordResetConfirmRequest(
        @NotBlank @Email
        @Size(max = 254)
        String email,

        @NotBlank @Size(min = 6, max = 6)
        String code,

        @NotBlank @Size(min = 8, max = 64)
        String newPassword
) {
}
