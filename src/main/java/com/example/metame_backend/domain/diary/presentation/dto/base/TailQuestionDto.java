package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.domain.TailQuestion;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.presentation.dto.MetacognitionSummaryDto;

import java.time.LocalDateTime;
import java.util.UUID;

public record TailQuestionDto(
        UUID tailId,
        UUID parentQuestionId,
        String questionText,
        String userAnswer,
        LocalDateTime createdAt,
        MetacognitionSummaryDto metacognition
) {
    public static TailQuestionDto from(TailQuestion tailQuestion) {
        return from(tailQuestion, null);
    }

    public static TailQuestionDto from(TailQuestion tailQuestion, MetacognitionSummary metacognition) {
        return new TailQuestionDto(
                tailQuestion.getTailId(),
                tailQuestion.getParentQuestionId(),
                tailQuestion.getQuestionText(),
                tailQuestion.getUserAnswer(),
                tailQuestion.getCreatedAt(),
                metacognition != null ? MetacognitionSummaryDto.from(metacognition) : null
        );
    }
}
