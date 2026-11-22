package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.MoodRecord;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface MoodRecordRepositoryPort {

    /** 기간(양 끝 포함) 안의 기분을 날짜 오름차순으로 돌려준다. */
    List<MoodRecord> findAllByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to);

    /** 같은 날짜의 기록이 있으면 덮어쓴다. */
    void save(MoodRecord record);
}
