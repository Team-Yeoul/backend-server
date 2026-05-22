package com.example.metame_backend.domain.user.presentation.dto.request;

import jakarta.validation.constraints.Email;

/**
 * API 스키마: UpdateAccountRequest (User_Aggregate/Request)
 */
public record UpdateAccountRequest(
        @Email
        String email
) {
}
