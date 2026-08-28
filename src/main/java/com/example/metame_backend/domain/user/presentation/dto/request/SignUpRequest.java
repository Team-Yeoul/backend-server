package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.security.SecureRandom;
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
                .username(generateDefaultUsername())
                .email(email)
                .passwordHash(passwordHash)
                .birthDate(birthDate)
                .role(UserRole.USER)
                .build();
    }

    // 가입 시점엔 클라이언트가 표시 이름을 입력하지 않으므로 기본 표시 이름을 발급한다 — 추후 별도 변경 API가 생기면 대체될 값
    private String generateDefaultUsername() {
        int suffix = new SecureRandom().nextInt(1_000_000);
        return "메타미" + String.format("%06d", suffix);
    }
}
