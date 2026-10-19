package com.example.metame_backend.domain.counseling.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ThreadMessageRequest(
        @NotBlank(message = "메시지 내용은 필수입니다")
        @Size(max = 4000, message = "메시지는 4000자를 넘을 수 없습니다")
        String content
) {
}
