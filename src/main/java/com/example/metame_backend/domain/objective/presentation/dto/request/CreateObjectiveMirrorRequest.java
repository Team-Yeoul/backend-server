package com.example.metame_backend.domain.objective.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateObjectiveMirrorRequest(
        @NotNull UUID recordId,
        @NotBlank
        @Size(max = 2000)
        String originalEmotion
) {
}
