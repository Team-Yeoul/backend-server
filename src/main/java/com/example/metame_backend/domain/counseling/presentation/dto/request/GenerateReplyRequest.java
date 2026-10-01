package com.example.metame_backend.domain.counseling.presentation.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record GenerateReplyRequest(
        @NotNull(message = "브랜치 ID는 필수입니다")
        @JsonAlias("branchId")
        UUID branchId
) {
}
