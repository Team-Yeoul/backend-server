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
    /** [fromInclusive, toExclusive) 구간(저장 시각 기준)에 생성된 리포트가 있는지 확인한다. */
    boolean existsByUserIdAndCreatedAtBetween(UUID userId, LocalDateTime fromInclusive, LocalDateTime toExclusive);
    /** DB 유니크 키(user, type, period_start)와 같은 기준의 중복 확인이다. */
    boolean existsByUserIdAndReportTypeAndPeriodStart(UUID userId, ReportType reportType, java.time.LocalDate periodStart);
    /** 같은 사용자의 리포트 생성을 직렬화하기 위해 사용자 행을 잠근다. 트랜잭션 안에서만 호출한다. */
    void lockUserForReportGeneration(UUID userId);
    Report save(Report report);
    Optional<Report> findById(UUID reportId);
    Page<Report> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);
    Page<Report> findByUserIdAndReportTypeOrderByCreatedAtDesc(UUID userId, ReportType reportType, Pageable pageable);
    Page<Report> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable);
}
