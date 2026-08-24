package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.TailQuestion;
import com.example.metame_backend.domain.diary.presentation.dto.base.TailQuestionDto;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;

public record TailQuestionResponse(
        TailQuestionDto tailQuestion
) {
    public static TailQuestionResponse of(TailQuestion tailQuestion) {
        return new TailQuestionResponse(TailQuestionDto.from(tailQuestion));
    }

    public static TailQuestionResponse of(TailQuestion tailQuestion, MetacognitionSummary metacognition) {
        return new TailQuestionResponse(TailQuestionDto.from(tailQuestion, metacognition));
    }
}
