package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase.TempChatSaveResult;

import java.util.UUID;

public record TempChatSaveResponse(
        String mode,
        UUID branchId,
        UUID sideThreadId
) {
    public static TempChatSaveResponse of(TempChatSaveResult result) {
        return new TempChatSaveResponse(result.mode().name(), result.branchId(), result.sideThreadId());
    }
}
