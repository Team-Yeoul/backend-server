package com.example.metame_backend.domain.counseling.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSessionRequest(
        @NotBlank(message = "세션 제목은 필수입니다")
        @Size(max = 255, message = "세션 제목은 255자를 넘을 수 없습니다")
        String title
) {
}
