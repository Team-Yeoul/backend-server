package com.example.metame_backend.domain.report.application.port.out;

import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface ReportRepositoryPort {

    ReportEntity save(ReportEntity report);

    Optional<ReportEntity> findById(UUID reportId);

    boolean existsByUserIdAndReportTypeAndPeriod(UUID userId, ReportType reportType, LocalDate startDate, LocalDate endDate);

    Page<ReportEntity> search(
            UUID userId,
            ReportType reportType,
            LocalDateTime startAt,
            LocalDateTime endAt,
            Pageable pageable
    );
}
