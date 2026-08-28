package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.DailyRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface DailyRecordRepositoryPort {

    DailyRecord save(DailyRecord record);

    Optional<DailyRecord> findById(UUID recordId);

    boolean existsByUserIdAndCreatedAtDate(UUID userId, LocalDate date);

    Page<DailyRecord> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<DailyRecord> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable);

    void delete(DailyRecord record);
}
