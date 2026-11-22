package com.example.metame_backend.domain.diary.application.port.in;

import com.example.metame_backend.domain.diary.domain.Mood;
import com.example.metame_backend.domain.diary.domain.MoodRecord;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MoodUseCase {

    MoodRecord recordMood(UUID userId, LocalDate date, Mood mood);

    List<MoodRecord> getMoods(UUID userId, LocalDate from, LocalDate to);
}
