package com.example.metame_backend.domain.diary.presentation.dto.request;

import com.example.metame_backend.domain.diary.domain.AnswerType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateDailyRecordRequest(
        @NotNull
        AnswerType answerType,

        @Size(max = 2000)
        String userAnswer,

        List<String> userAnswerTags,

        @Size(max = 50)
        String emotionTag,

        @Size(max = 1000)
        String sceneDescription,

        @NotNull
        Boolean isMyselfMoment,

        @Size(max = 1000)
        String myselfMomentDesc
) {}
