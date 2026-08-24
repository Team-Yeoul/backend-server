package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record SignUpRequest(
        @NotBlank @Email @Size(max = 254)
        String email,

        @NotBlank @Size(min = 8, max = 64)
        String password,

        @NotNull
        LocalDate birthDate
) {
    public User toDomain(String passwordHash) {
        return User.builder()
                .email(email)
                .passwordHash(passwordHash)
                .birthDate(birthDate)
                .role(UserRole.USER)
                .build();
    }
}
