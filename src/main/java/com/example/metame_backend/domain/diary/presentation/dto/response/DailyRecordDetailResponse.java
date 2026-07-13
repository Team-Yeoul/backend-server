package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.presentation.dto.base.DailyQuestionDto;
import com.example.metame_backend.domain.diary.presentation.dto.base.DailyRecordDto;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogTriggerDto;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DailyRecordDetailResponse(
        DailyRecordDto record,
        List<DailyQuestionDto> questions,
        List<MetacogTriggerDto> triggers
) {
    public static DailyRecordDetailResponse of(
            DailyRecordEntity record,
            List<DailyQuestionEntity> questions,
            List<MetacogTriggerEntity> triggers) {
        return of(record, questions, triggers, Map.of());
    }

    public static DailyRecordDetailResponse of(
            DailyRecordEntity record,
            List<DailyQuestionEntity> questions,
            List<MetacogTriggerEntity> triggers,
            Map<UUID, MetacognitionSummary> metacognitionByQuestionId) {
        return new DailyRecordDetailResponse(
                DailyRecordDto.from(record),
                questions.stream()
                        .map(question -> DailyQuestionDto.from(
                                question,
                                metacognitionByQuestionId.get(question.getQuestionId())
                        ))
                        .toList(),
                triggers.stream().map(MetacogTriggerDto::from).toList()
        );
    }
}
