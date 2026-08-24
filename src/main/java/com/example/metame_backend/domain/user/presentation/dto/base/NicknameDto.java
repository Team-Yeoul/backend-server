package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.domain.Nickname;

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
    public static NicknameDto from(Nickname nickname) {
        return new NicknameDto(
                nickname.getNicknameId(),
                nickname.getUserId(),
                nickname.getNicknameType().name(),
                nickname.getMonsterId(),
                nickname.getReason(),
                nickname.getCreatedBy(),
                nickname.getCreatedAt()
        );
    }
}
