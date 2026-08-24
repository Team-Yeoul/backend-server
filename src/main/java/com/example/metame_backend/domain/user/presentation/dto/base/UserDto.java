package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.domain.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record UserDto(
        UUID userId,
        String email,
        String role,
        LocalDate birthDate,
        LocalDateTime createdAt
) {
    public static UserDto from(User user) {
        return new UserDto(
                user.getUserId(),
                user.getEmail(),
                user.getRole().name(),
                user.getBirthDate(),
                user.getCreatedAt()
        );
    }
}
