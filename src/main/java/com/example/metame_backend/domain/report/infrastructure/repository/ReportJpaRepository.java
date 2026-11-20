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
import java.util.Optional;
import java.util.UUID;

public interface ReportJpaRepository extends JpaRepository<ReportEntity, UUID> {

    @Query("""
            SELECT r FROM ReportEntity r
            WHERE r.userId = :userId
              AND (:reportType IS NULL OR r.reportType = :reportType)
              AND (CAST(:startAt AS timestamp) IS NULL OR r.createdAt >= :startAt)
              AND (CAST(:endExclusive AS timestamp) IS NULL OR r.createdAt < :endExclusive)
            ORDER BY r.createdAt DESC
            """)
    Page<ReportEntity> findByFilters(
            @Param("userId") UUID userId,
            @Param("reportType") ReportType reportType,
            @Param("startAt") LocalDateTime startAt,
            @Param("endExclusive") LocalDateTime endExclusive,
            Pageable pageable);

    // 저장 시각은 UTC 로컬 시각이다. 호출부가 KST 하루의 경계를 UTC로 바꿔 [fromInclusive, toExclusive)를 넘긴다.
    @Query("""
            SELECT COUNT(r) > 0 FROM ReportEntity r
            WHERE r.userId = :userId
              AND r.createdAt >= :fromInclusive
              AND r.createdAt < :toExclusive
            """)
    boolean existsCreatedBetween(
            @Param("userId") UUID userId,
            @Param("fromInclusive") LocalDateTime fromInclusive,
            @Param("toExclusive") LocalDateTime toExclusive);

    // DB 유니크 인덱스 uk_reports_user_type_period_start (V14)와 같은 키로 중복을 확인한다
    boolean existsByUserIdAndReportTypeAndPeriodStart(UUID userId, ReportType reportType, LocalDate periodStart);

    // 같은 사용자의 리포트 생성을 직렬화하는 행 잠금 (SELECT ... FOR UPDATE). 트랜잭션 안에서만 사용한다.
    @Query(value = "SELECT user_id FROM users WHERE user_id = :userId FOR UPDATE", nativeQuery = true)
    Optional<UUID> findUserIdForUpdate(@Param("userId") UUID userId);

    Page<ReportEntity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<ReportEntity> findByUserIdAndReportTypeOrderByCreatedAtDesc(UUID userId, ReportType reportType, Pageable pageable);

    Page<ReportEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable);
}
