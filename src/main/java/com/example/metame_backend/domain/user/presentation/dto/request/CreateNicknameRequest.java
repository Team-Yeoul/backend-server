package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.NicknameType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateNicknameRequest(
        @NotNull
        NicknameType nicknameType,

        @NotNull
        UUID monsterId,

        @NotBlank @Size(min = 1, max = 200)
        String reason
) {
    public Nickname toDomain(UUID targetUserId, UUID createdByUserId) {
        return Nickname.builder()
                .userId(targetUserId)
                .nicknameType(nicknameType)
                .monsterId(monsterId)
                .reason(reason)
                .createdBy(createdByUserId)
                .build();
    }
}
