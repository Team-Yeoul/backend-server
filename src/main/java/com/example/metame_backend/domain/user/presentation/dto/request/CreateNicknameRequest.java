package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * API 스키마: CreateNicknameRequest (User_Aggregate/Request)
 */
public record CreateNicknameRequest(
        @NotNull
        NicknameType nicknameType,

        @NotBlank @Size(min = 1, max = 50)
        String nickname,

        @NotBlank @Size(min = 1, max = 200)
        String reason
) {
    public NicknameEntity toEntity(UUID targetUserId, UUID createdByUserId) {
        return NicknameEntity.builder()
                .userId(targetUserId)
                .nicknameType(nicknameType)
                .nickname(nickname)
                .reason(reason)
                .createdBy(createdByUserId)
                .build();
    }
}
