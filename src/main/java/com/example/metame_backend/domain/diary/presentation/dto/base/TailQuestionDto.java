package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.infrastructure.entity.TailQuestionEntity;

import java.time.LocalDateTime;
import java.util.UUID;

public record TailQuestionDto(
        UUID tailId,
        UUID parentQuestionId,
        String questionText,
        String userAnswer,
        LocalDateTime createdAt
) {
    public static TailQuestionDto from(TailQuestionEntity entity) {
        return new TailQuestionDto(
                entity.getTailId(),
                entity.getParentQuestionId(),
                entity.getQuestionText(),
                entity.getUserAnswer(),
                entity.getCreatedAt()
        );
    }
}
