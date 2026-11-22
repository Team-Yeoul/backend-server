package com.example.metame_backend.domain.diary.support;

import com.example.metame_backend.domain.diary.application.port.out.MoodRecordRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MoodRecord;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public class FakeMoodRecordRepository implements MoodRecordRepositoryPort {

    private final Map<String, MoodRecord> records = new TreeMap<>();

    @Override
    public List<MoodRecord> findAllByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to) {
        return records.values().stream()
                .filter(r -> r.userId().equals(userId))
                .filter(r -> !r.date().isBefore(from) && !r.date().isAfter(to))
                .sorted(Comparator.comparing(MoodRecord::date))
                .toList();
    }

    @Override
    public void save(MoodRecord record) {
        records.put(record.userId() + ":" + record.date(), record);
    }
}
