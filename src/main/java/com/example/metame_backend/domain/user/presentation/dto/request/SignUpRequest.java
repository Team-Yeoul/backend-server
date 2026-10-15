package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

import java.security.SecureRandom;
import java.time.LocalDate;

public record SignUpRequest(
        @NotBlank @Email @Size(max = 254)
        String email,

        @NotBlank @Size(min = 8, max = 64)
        String password,

        @NotNull
        LocalDate birthDate,

        @Size(min = 1, max = 50) @Pattern(regexp = "(?s).*\\S.*")
        String username
) {
    public SignUpRequest(String email, String password, LocalDate birthDate) {
        this(email, password, birthDate, null);
    }

    public User toDomain(String passwordHash) {
        return User.builder()
                .username(username == null ? generateDefaultUsername() : username.strip())
                .email(email)
                .passwordHash(passwordHash)
                .birthDate(birthDate)
                .role(UserRole.USER)
                .build();
    }

    // Preserve compatibility with clients that do not yet collect a display name.
    private String generateDefaultUsername() {
        int suffix = new SecureRandom().nextInt(1_000_000);
        return "메타미" + String.format("%06d", suffix);
    }
}
