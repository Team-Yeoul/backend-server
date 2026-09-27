package com.example.metame_backend.domain.counseling.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;

public record UpdateSessionRequest(
        @NotBlank(message = "세션 제목은 필수입니다")
        String title
) {}
