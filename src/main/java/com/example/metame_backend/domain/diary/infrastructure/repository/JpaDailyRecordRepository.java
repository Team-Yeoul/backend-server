package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public interface JpaDailyRecordRepository extends JpaRepository<DailyRecordEntity, UUID> {

    @Query("SELECT COUNT(r) > 0 FROM DailyRecordEntity r WHERE r.userId = :userId AND r.recordedDate = :date")
    boolean existsByUserIdAndCreatedAtDate(@Param("userId") UUID userId, @Param("date") LocalDate date);

    Page<DailyRecordEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<DailyRecordEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable);
}
