package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;

import java.time.LocalDateTime;
import java.util.UUID;

public record NicknameDto(
        UUID nicknameId,
        UUID userId,
        String nicknameType,
        UUID monsterId,
        String reason,
        UUID createdBy,
        LocalDateTime createdAt
) {
    public static NicknameDto from(NicknameEntity entity) {
        return new NicknameDto(
                entity.getNicknameId(),
                entity.getUserId(),
                entity.getNicknameType().name(),
                entity.getMonsterId(),
                entity.getReason(),
                entity.getCreatedBy(),
                entity.getCreatedAt()
        );
    }
}
