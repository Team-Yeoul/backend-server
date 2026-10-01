package com.example.metame_backend.domain.report.application.port.out;

import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface ReportRepositoryPort {
    Page<Report> findByFilters(UUID userId, ReportType reportType, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable);
    boolean existsByUserIdAndCreatedAtDate(UUID userId, java.time.LocalDate date);
    boolean existsByUserIdAndReportTypeAndPeriodStartAndPeriodEnd(
            UUID userId,
            ReportType reportType,
            java.time.LocalDate periodStart,
            java.time.LocalDate periodEnd
    );
    Report save(Report report);
    Optional<Report> findById(UUID reportId);
    Page<Report> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);
    Page<Report> findByUserIdAndReportTypeOrderByCreatedAtDesc(UUID userId, ReportType reportType, Pageable pageable);
    Page<Report> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable);
}
