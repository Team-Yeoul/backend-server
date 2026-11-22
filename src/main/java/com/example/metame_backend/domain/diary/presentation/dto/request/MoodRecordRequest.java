package com.example.metame_backend.domain.diary.presentation.dto.request;

import com.example.metame_backend.domain.diary.domain.Mood;
import jakarta.validation.constraints.NotNull;

public record MoodRecordRequest(
        @NotNull
        Mood mood
) {
}
