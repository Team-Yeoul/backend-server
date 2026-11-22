package com.example.metame_backend.domain.diary.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** 사용자의 날짜별 기분 한 건. 같은 날짜에 다시 기록하면 덮어쓴다. */
public record MoodRecord(UUID userId, LocalDate date, Mood mood, LocalDateTime updatedAt) {
}
