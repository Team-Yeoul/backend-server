package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.QuestionType;

public record TodayQuestionResponse(
        QuestionType questionType,
        String questionText
) {
    public static TodayQuestionResponse of(QuestionType type, String text) {
        return new TodayQuestionResponse(type, text);
    }
}
