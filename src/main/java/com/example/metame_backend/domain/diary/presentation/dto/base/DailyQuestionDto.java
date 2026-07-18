package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.domain.AnswerType;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.presentation.dto.MetacognitionSummaryDto;

import java.util.List;
import java.util.UUID;

public record DailyQuestionDto(
        UUID questionId,
        UUID recordId,
        QuestionType questionType,
        String questionText,
        AnswerType answerType,
        String userAnswer,
        List<String> userAnswerTags,
        String emotionTag,
        String sceneDescription,
        boolean isMyselfMoment,
        String myselfMomentDesc,
        int depthScore,
        MetacognitionSummaryDto metacognition
) {
    public static DailyQuestionDto from(DailyQuestionEntity entity) {
        return from(entity, null);
    }

    public static DailyQuestionDto from(DailyQuestionEntity entity, MetacognitionSummary metacognition) {
        return new DailyQuestionDto(
                entity.getQuestionId(),
                entity.getRecordId(),
                entity.getQuestionType(),
                entity.getQuestionText(),
                entity.getAnswerType(),
                entity.getUserAnswer(),
                entity.getUserAnswerTagsList(),
                entity.getEmotionTag(),
                entity.getSceneDescription(),
                entity.isMyselfMoment(),
                entity.getMyselfMomentDesc(),
                entity.getDepthScore(),
                metacognition != null ? MetacognitionSummaryDto.from(metacognition) : null
        );
    }
}
