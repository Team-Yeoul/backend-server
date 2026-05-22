package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * API 스키마: SignUpRequest (User_Aggregate/Request)
 */
public record SignUpRequest(
        @NotBlank @Email
        String email,

        @NotBlank @Size(min = 8, max = 64)
        String password,

        @NotNull
        LocalDate birthDate
) {
    public UserEntity toEntity(String passwordHash) {
        return UserEntity.builder()
                .email(email)
                .passwordHash(passwordHash)
                .birthDate(birthDate)
                .build();
    }
}
