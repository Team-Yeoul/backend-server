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

    public LocalDate getRecordDate() {
        return createdAt != null ? createdAt.toLocalDate() : null;
    }
}
