package com.example.metame_backend.domain.counseling.presentation.dto.request;

import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase.TempChatSaveMode;
import jakarta.validation.constraints.NotNull;

public record TempChatSaveRequest(
        @NotNull(message = "저장 방식은 필수입니다")
        TempChatSaveMode mode
) {
}
