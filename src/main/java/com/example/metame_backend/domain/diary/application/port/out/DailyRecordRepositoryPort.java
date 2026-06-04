package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface DailyRecordRepositoryPort {

    DailyRecordEntity save(DailyRecordEntity entity);

    Optional<DailyRecordEntity> findById(UUID recordId);

    boolean existsByUserIdAndCreatedAtDate(UUID userId, LocalDate date);

    Page<DailyRecordEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    void delete(DailyRecordEntity entity);
}
