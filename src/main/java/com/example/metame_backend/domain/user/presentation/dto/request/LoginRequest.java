package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * API 스키마: LoginRequest (User_Aggregate/Request)
 */
public record LoginRequest(
        @NotBlank @Email
        @Size(max = 255)
        String email,

        @NotBlank @Size(min = 8, max = 64)
        String password
) {
}
