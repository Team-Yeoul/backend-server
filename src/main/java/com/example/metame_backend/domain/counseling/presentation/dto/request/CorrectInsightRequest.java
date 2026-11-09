package com.example.metame_backend.domain.counseling.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CorrectInsightRequest(
        @NotBlank(message = "수정할 내용은 필수입니다")
        @Size(max = 4000, message = "내용은 4000자를 넘을 수 없습니다")
        String content
) {
}
