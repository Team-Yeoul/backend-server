package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;

public record SignUpRequest(
        @NotBlank @Email @Size(max = 254)
        String email,

        @NotBlank @Size(min = 8, max = 64)
        String password,

        @NotNull
        LocalDate birthDate,

        @Size(min = 1, max = 50) @Pattern(regexp = "(?s).*\\S.*")
        String username,

        // 선택 필드. 보내면 SERVICE, PRIVACY가 반드시 true여야 한다. 생략하면 동의 기록을 만들지 않는다.
        @Valid
        List<@NotNull ConsentAgreement> consents
) {
    public SignUpRequest(String email, String password, LocalDate birthDate) {
        this(email, password, birthDate, null, null);
    }

    public SignUpRequest(String email, String password, LocalDate birthDate, String username) {
        this(email, password, birthDate, username, null);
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
