package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class User {

    private final UUID userId;
    private final String username;
    @With private final String email;
    @With private final String passwordHash;
    private final UserRole role;
    private final LocalDate birthDate;
    @With private final LocalDateTime deletedAt;
    private final LocalDateTime guardianConsentAt;
    private final LocalDateTime createdAt;

    public boolean isAdult() {
        return isAdult(LocalDate.now());
    }

    public boolean isAdult(LocalDate referenceDate) {
        if (birthDate == null) {
            return false;
        }
        return !birthDate.plusYears(14).isAfter(referenceDate);
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public User withdraw() {
        return this.withEmail("withdrawn_" + userId + "@deleted.metame.local")
                .withDeletedAt(LocalDateTime.now());
    }
}
