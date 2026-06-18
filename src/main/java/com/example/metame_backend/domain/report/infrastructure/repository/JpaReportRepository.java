package com.example.metame_backend.domain.report.infrastructure.repository;

import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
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

public interface JpaReportRepository extends JpaRepository<ReportEntity, UUID>, ReportRepositoryPort {

    @Override
    @Query(value = """
            SELECT COUNT(*) > 0
            FROM reports r
            WHERE r.user_id = :userId
              AND r.report_type = :#{#reportType.name()}
              AND r.content -> 'period' ->> 'start_date' = CAST(:startDate AS text)
              AND r.content -> 'period' ->> 'end_date' = CAST(:endDate AS text)
            """, nativeQuery = true)
    boolean existsByUserIdAndReportTypeAndPeriod(
            @Param("userId") UUID userId,
            @Param("reportType") ReportType reportType,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Override
    @Query("""
            SELECT r
            FROM ReportEntity r
            WHERE r.userId = :userId
              AND (:reportType IS NULL OR r.reportType = :reportType)
              AND (:startAt IS NULL OR r.createdAt >= :startAt)
              AND (:endAt IS NULL OR r.createdAt <= :endAt)
            ORDER BY r.createdAt DESC
            """)
    Page<ReportEntity> search(
            @Param("userId") UUID userId,
            @Param("reportType") ReportType reportType,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt,
            Pageable pageable
    );
}
