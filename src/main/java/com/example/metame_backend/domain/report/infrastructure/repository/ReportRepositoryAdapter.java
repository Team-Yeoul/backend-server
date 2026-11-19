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
    public boolean existsByUserIdAndCreatedAtBetween(UUID userId, LocalDateTime fromInclusive, LocalDateTime toExclusive) {
        return reportJpaRepository.existsCreatedBetween(userId, fromInclusive, toExclusive);
    }

    @Override
    public boolean existsByUserIdAndReportTypeAndPeriodStart(UUID userId, ReportType reportType, LocalDate periodStart) {
        return reportJpaRepository.existsByUserIdAndReportTypeAndPeriodStart(userId, reportType, periodStart);
    }

    @Override
    public void lockUserForReportGeneration(UUID userId) {
        reportJpaRepository.findUserIdForUpdate(userId);
    }

    // 중복 키 위반을 호출부(ReportService)에서 잡을 수 있도록 flush까지 수행한다
    @Override
    public Report save(Report report) {
        return reportJpaRepository.saveAndFlush(ReportEntity.fromDomain(report)).toDomain();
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
