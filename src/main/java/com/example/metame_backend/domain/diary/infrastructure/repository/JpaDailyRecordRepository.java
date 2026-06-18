package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface JpaDailyRecordRepository extends JpaRepository<DailyRecordEntity, UUID>, DailyRecordRepositoryPort {

    @Override
    @Query("SELECT COUNT(r) > 0 FROM DailyRecordEntity r WHERE r.userId = :userId AND CAST(r.createdAt AS date) = :date")
    boolean existsByUserIdAndCreatedAtDate(@Param("userId") UUID userId, @Param("date") LocalDate date);

    @Override
    Page<DailyRecordEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    @Override
    Page<DailyRecordEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, java.time.LocalDateTime startAt, java.time.LocalDateTime endAt, Pageable pageable);

    @Override
    List<DailyRecordEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt);
}
