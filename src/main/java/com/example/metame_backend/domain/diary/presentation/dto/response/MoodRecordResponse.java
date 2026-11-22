package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.Mood;
import com.example.metame_backend.domain.diary.domain.MoodRecord;

import java.time.LocalDate;
import java.util.List;

/** 날짜별 기분. 목록 응답은 items로 감싼다. */
public record MoodRecordResponse(
        LocalDate date,
        Mood mood,
        String label,
        int score
) {

    public static MoodRecordResponse from(MoodRecord record) {
        return new MoodRecordResponse(record.date(), record.mood(), record.mood().getLabel(), record.mood().getScore());
    }

    public record ListResponse(List<MoodRecordResponse> items) {

        public static ListResponse of(List<MoodRecord> records) {
            return new ListResponse(records.stream().map(MoodRecordResponse::from).toList());
        }
    }
}
