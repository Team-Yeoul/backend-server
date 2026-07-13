package com.example.metame_backend.domain.diary.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class DailyRecord {

    private final UUID recordId;
    private final UUID userId;
    private final LocalDateTime createdAt;
    private final LocalDateTime recordedAt;
    private final LocalDate recordedDate;

    public LocalDate getRecordDate() {
        if (recordedDate != null) {
            return recordedDate;
        }
        LocalDateTime effectiveRecordedAt = recordedAt != null ? recordedAt : createdAt;
        return effectiveRecordedAt != null ? effectiveRecordedAt.toLocalDate() : null;
    }
}
