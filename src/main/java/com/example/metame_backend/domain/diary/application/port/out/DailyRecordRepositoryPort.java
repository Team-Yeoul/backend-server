package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DailyRecordRepositoryPort {

    DailyRecordEntity save(DailyRecordEntity entity);

    Optional<DailyRecordEntity> findById(UUID recordId);

    boolean existsByUserIdAndCreatedAtDate(UUID userId, LocalDate date);

    Page<DailyRecordEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<DailyRecordEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, java.time.LocalDateTime startAt, java.time.LocalDateTime endAt, Pageable pageable);

    List<DailyRecordEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt);

    void delete(DailyRecordEntity entity);
}
