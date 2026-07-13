package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.infrastructure.entity.TailQuestionEntity;
import com.example.metame_backend.domain.diary.presentation.dto.base.TailQuestionDto;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;

public record TailQuestionResponse(
        TailQuestionDto tailQuestion
) {
    public static TailQuestionResponse of(TailQuestionEntity entity) {
        return new TailQuestionResponse(TailQuestionDto.from(entity));
    }

    public static TailQuestionResponse of(TailQuestionEntity entity, MetacognitionSummary metacognition) {
        return new TailQuestionResponse(TailQuestionDto.from(entity, metacognition));
    }
}
