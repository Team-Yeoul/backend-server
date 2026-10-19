package com.example.metame_backend.domain.counseling.presentation.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AnchorMessageRequest(
        @NotNull(message = "기준 메시지 ID는 필수입니다")
        UUID anchorMessageId
) {
}
