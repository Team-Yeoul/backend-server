package com.example.metame_backend.domain.diary.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateTailQuestionAnswerRequest(
        @NotBlank @Size(max = 2000)
        String userAnswer
) {}
