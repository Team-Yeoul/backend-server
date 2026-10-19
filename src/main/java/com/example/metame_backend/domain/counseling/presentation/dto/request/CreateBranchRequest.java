package com.example.metame_backend.domain.counseling.presentation.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateBranchRequest(
        @NotNull(message = "분기 메시지 ID는 필수입니다")
        UUID forkMessageId
) {
}
