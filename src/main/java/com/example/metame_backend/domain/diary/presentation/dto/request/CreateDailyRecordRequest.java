package com.example.metame_backend.domain.diary.presentation.dto.request;

import com.example.metame_backend.domain.diary.domain.AnswerType;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateDailyRecordRequest(
        AnswerType answerType,

        @Size(max = 2000)
        String userAnswer,

        @Size(max = 20)
        List<@Size(max = 50) String> userAnswerTags,

        @Size(max = 50)
        String emotionTag,

        @Size(max = 1000)
        String sceneDescription,

        Boolean isMyselfMoment,

        @Size(max = 1000)
        String myselfMomentDesc
) {
    public AnswerType resolvedAnswerType() {
        return answerType != null ? answerType : AnswerType.TEXT;
    }
}
