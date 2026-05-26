package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record UserDto(
        UUID userId,
        String email,
        String role,
        LocalDate birthDate,
        String subscriptionTier,
        LocalDateTime createdAt
) {
    public static UserDto from(UserEntity entity) {
        return new UserDto(
                entity.getUserId(),
                entity.getEmail(),
                entity.getRole().name(),
                entity.getBirthDate(),
                entity.getSubscriptionTier().name(),
                entity.getCreatedAt()
        );
    }
}
