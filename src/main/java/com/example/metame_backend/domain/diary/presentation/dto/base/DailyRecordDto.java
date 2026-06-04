package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;

import java.time.LocalDateTime;
import java.util.UUID;

public record DailyRecordDto(
        UUID recordId,
        UUID userId,
        LocalDateTime createdAt
) {
    public static DailyRecordDto from(DailyRecordEntity entity) {
        return new DailyRecordDto(entity.getRecordId(), entity.getUserId(), entity.getCreatedAt());
    }
}
