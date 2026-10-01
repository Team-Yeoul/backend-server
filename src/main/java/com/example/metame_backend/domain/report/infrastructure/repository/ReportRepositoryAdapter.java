package com.example.metame_backend.domain.report.infrastructure.repository;

import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ReportRepositoryAdapter implements ReportRepositoryPort {

    private final ReportJpaRepository reportJpaRepository;

    @Override
    public Page<Report> findByFilters(UUID userId, ReportType reportType, LocalDateTime startAt,
                                    LocalDateTime endAt, Pageable pageable) {
        return reportJpaRepository.findByFilters(userId, reportType, startAt, endAt, pageable)
                .map(ReportEntity::toDomain);
    }

    @Override
    public boolean existsByUserIdAndCreatedAtDate(UUID userId, LocalDate date) {
        return reportJpaRepository.existsByUserIdAndCreatedAtDate(userId, date);
    }

    @Override
    public boolean existsByUserIdAndReportTypeAndPeriodStartAndPeriodEnd(
            UUID userId,
            ReportType reportType,
            LocalDate periodStart,
            LocalDate periodEnd
    ) {
        return reportJpaRepository.existsByUserIdAndReportTypeAndPeriodStartAndPeriodEnd(
                userId, reportType, periodStart, periodEnd);
    }

    @Override
    public Report save(Report report) {
        return reportJpaRepository.save(ReportEntity.fromDomain(report)).toDomain();
    }

    @Override
    public Optional<Report> findById(UUID reportId) {
        return reportJpaRepository.findById(reportId).map(ReportEntity::toDomain);
    }

    @Override
    public Page<Report> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable) {
        return reportJpaRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(ReportEntity::toDomain);
    }

    @Override
    public Page<Report> findByUserIdAndReportTypeOrderByCreatedAtDesc(UUID userId, ReportType reportType, Pageable pageable) {
        return reportJpaRepository.findByUserIdAndReportTypeOrderByCreatedAtDesc(userId, reportType, pageable)
                .map(ReportEntity::toDomain);
    }

    @Override
    public Page<Report> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId,
            LocalDateTime startAt,
            LocalDateTime endAt,
            Pageable pageable
    ) {
        return reportJpaRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, startAt, endAt, pageable)
                .map(ReportEntity::toDomain);
    }
}
