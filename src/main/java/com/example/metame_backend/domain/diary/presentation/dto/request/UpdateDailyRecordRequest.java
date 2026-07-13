package com.example.metame_backend.domain.diary.presentation.dto.request;

import jakarta.validation.constraints.Size;

public record UpdateDailyRecordRequest(
        @Size(max = 2000)
        String userAnswer,

        @Size(max = 50)
        String emotionTag,

        @Size(max = 1000)
        String sceneDescription,

        Boolean isMyselfMoment,

        @Size(max = 1000)
        String myselfMomentDesc
) {}
