package com.example.metame_backend.domain.report.infrastructure.repository;

import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public interface ReportJpaRepository extends JpaRepository<ReportEntity, UUID> {

    @Query("""
            SELECT r FROM ReportEntity r
            WHERE r.userId = :userId
              AND (:reportType IS NULL OR r.reportType = :reportType)
              AND (CAST(:startAt AS timestamp) IS NULL OR r.createdAt >= :startAt)
              AND (CAST(:endAt AS timestamp) IS NULL OR r.createdAt <= :endAt)
            ORDER BY r.createdAt DESC
            """)
    Page<ReportEntity> findByFilters(
            @Param("userId") UUID userId,
            @Param("reportType") ReportType reportType,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt,
            Pageable pageable);

    @Query("SELECT COUNT(r) > 0 FROM ReportEntity r WHERE r.userId = :userId AND CAST(r.createdAt AS date) = :date")
    boolean existsByUserIdAndCreatedAtDate(@Param("userId") UUID userId, @Param("date") LocalDate date);

    boolean existsByUserIdAndReportTypeAndPeriodStartAndPeriodEnd(
            UUID userId,
            ReportType reportType,
            LocalDate periodStart,
            LocalDate periodEnd
    );

    Page<ReportEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<ReportEntity> findByUserIdAndReportTypeOrderByCreatedAtDesc(UUID userId, ReportType reportType, Pageable pageable);

    Page<ReportEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable);
}
