package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.domain.DailyRecord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record DailyRecordDto(
        UUID recordId,
        UUID userId,
        LocalDateTime recordedAt,
        LocalDate recordedDate
) {
    public static DailyRecordDto from(DailyRecord record) {
        return new DailyRecordDto(
                record.getRecordId(),
                record.getUserId(),
                record.getRecordedAt() != null ? record.getRecordedAt() : record.getCreatedAt(),
                record.getRecordDate()
        );
    }
}
