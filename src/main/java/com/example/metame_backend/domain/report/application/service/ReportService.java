package com.example.metame_backend.domain.report.application.service;

import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase;
import com.example.metame_backend.domain.notification.domain.NotificationType;
import com.example.metame_backend.domain.report.application.port.in.ReportUseCase;
import com.example.metame_backend.domain.report.application.port.out.ReportAIPort;
import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.presentation.dto.request.GenerateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportResponse;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionAnalysisService;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.presentation.dto.MetacognitionSummaryDto;
import com.example.metame_backend.domain.objective.application.service.ObjectiveCatalogPolicy;
import com.example.metame_backend.global.common.KstTime;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.context.annotation.DependsOn;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 리포트 생성·조회 서비스.
 *
 * 생성 규칙: 사용자당 하루(KST 달력일) 1건, 같은 유형과 시작일의 리포트는 하나만 존재한다(DB 유니크 키와 동일).
 * 트랜잭션 경계: 사전 검증(읽기) → AI 호출(트랜잭션 밖) → 사용자 행 잠금 후 재검증과 저장(짧은 트랜잭션).
 * AI 호출이 실패하면 아무 행도 쓰지 않으므로 같은 기간의 재생성이 막히지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
// 리포트 AI 프로바이더가 없으면 기동 단계에서 실패하도록 가드를 먼저 생성한다
@DependsOn("reportAIProviderGuard")
public class ReportService implements ReportUseCase {

    /** V14에서 만든 리포트 유니크 인덱스 이름. 중복 저장 위반을 식별할 때 쓴다. */
    /** 리포트 기간 최대 길이(일). LIFETIME 리포트가 가입 이후 전체를 담을 수 있는 10년으로 둔다. */
    private static final long MAX_PERIOD_DAYS = 3650;

    private static final String PERIOD_START_UNIQUE_INDEX = "uk_reports_user_type_period_start";

    private final ReportRepositoryPort reportRepository;
    private final ReportAIPort reportAIPort;
    private final MetacognitionAnalysisService metacognitionAnalysisService;
    private final ObjectiveCatalogPolicy objectiveCatalogPolicy;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;
    private final NotificationUseCase notificationUseCase;

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ReportResponse createReport(UUID userId, GenerateReportRequest request) {
        if (request.periodEnd().isBefore(request.periodStart())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }
        if (ChronoUnit.DAYS.between(request.periodStart(), request.periodEnd()) > MAX_PERIOD_DAYS) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "리포트 기간은 최대 10년입니다.");
        }
        // AI 호출 전에 거절한다. 최종 확인은 아래 saveWithinLock에서 잠금 뒤에 다시 한다.
        LocalDate today = KstTime.today(clock);
        assertWithinDailyLimit(userId, today);
        assertNotDuplicated(userId, request.reportType(), request.periodStart());

        MetacognitionSummary metacognitionSummary = metacognitionAnalysisService.getUserSummary(
                userId,
                request.periodStart(),
                request.periodEnd()
        );
        Map<String, Object> objectiveCatalog = Map.of(
                "badge_gate_passed", metacognitionSummary.isBadgeEligible(),
                "monster_candidates", objectiveCatalogPolicy.recommendMonsters(metacognitionSummary)
        );
        // AI 호출은 트랜잭션 밖에서 수행한다. 실패하면 예외가 그대로 전파되어 아래 저장 단계에 도달하지 않는다.
        Map<String, Object> content = reportAIPort.generateReportContent(
                request.reportType(),
                request.periodStart(),
                request.periodEnd(),
                buildPeriodSummaryComputed(metacognitionSummary),
                objectiveCatalog
        );
        // 생성 시각과 일 단위 판정은 잠금을 얻은 뒤 한 번 캡처한 순간에서 함께 계산한다(saveWithinLock).
        // 리포트와 알림을 같은 트랜잭션에서 저장한다. 둘 중 하나만 남는 일이 없다. 푸시는 커밋 뒤에 나간다.
        Report saved = transactionTemplate.execute(status -> {
            Report report = saveWithinLock(userId, request, content);
            notificationUseCase.record(userId, NotificationType.REPORT_READY,
                    "리포트가 준비됐어요", "새 리포트를 확인해 보세요.", report.getReportId().toString());
            return report;
        });
        log.info("Report created: userId={}, reportId={}", userId, saved.getReportId());
        return ReportResponse.of(saved);
    }

    /**
     * 사용자 행을 잠근 뒤 한도와 중복을 다시 확인하고 저장한다.
     * 잠금 덕분에 동시 요청이 같은 날 두 건을 저장할 수 없다. 유니크 인덱스 위반은 중복 오류로 번역한다.
     */
    private Report saveWithinLock(UUID userId, GenerateReportRequest request, Map<String, Object> content) {
        reportRepository.lockUserForReportGeneration(userId);
        // 잠금 뒤 한 번만 시각을 읽고, 한도 판정(KST 날짜)과 저장 시각(UTC 로컬)을 같은 순간에서 계산한다.
        Instant now = clock.instant();
        assertWithinDailyLimit(userId, KstTime.today(Clock.fixed(now, clock.getZone())));
        assertNotDuplicated(userId, request.reportType(), request.periodStart());
        Report report = Report.builder()
                .userId(userId)
                .reportType(request.reportType())
                .periodStart(request.periodStart())
                .periodEnd(request.periodEnd())
                .content(content)
                .accuracy(0.0)
                .nicknameUnlocked(false)
                .dayZeroUnlocked(false)
                .createdAt(LocalDateTime.ofInstant(now, KstTime.STORAGE))
                .build();
        try {
            return reportRepository.save(report);
        } catch (DataIntegrityViolationException e) {
            if (isPeriodStartUniqueViolation(e)) {
                throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
            }
            throw e;
        }
    }

    /** KST 하루 [00:00, 다음날 00:00) 동안 생성된 리포트가 있으면 한도 초과다. */
    private void assertWithinDailyLimit(UUID userId, LocalDate kstToday) {
        if (reportRepository.existsByUserIdAndCreatedAtBetween(
                userId,
                KstTime.storedStartOfDay(kstToday),
                KstTime.storedStartOfDay(kstToday.plusDays(1)))) {
            throw new BusinessException(ErrorCode.REPORT_DAILY_LIMIT_EXCEEDED);
        }
    }

    private void assertNotDuplicated(UUID userId, ReportType reportType, LocalDate periodStart) {
        if (reportRepository.existsByUserIdAndReportTypeAndPeriodStart(userId, reportType, periodStart)) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
        }
    }

    private boolean isPeriodStartUniqueViolation(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(PERIOD_START_UNIQUE_INDEX)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ReportListResponse listReports(UUID userId, ReportType reportType, int page, int size, LocalDate startDate, LocalDate endDate) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage - 1, safeSize);

        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }
        // 날짜 필터는 KST 달력일 기준이다. 저장 시각(UTC)으로 바꾸고, 종료일은 다음 날 0시를 제외 경계로 쓴다.
        // 나노초 단위 빼기 대신 제외 경계를 쓰면 DB 정밀도와 무관하게 다음 날 리포트가 들어오지 않는다.
        LocalDateTime startAt = startDate != null ? KstTime.storedStartOfDay(startDate) : null;
        LocalDateTime endExclusive = endDate != null
                ? KstTime.storedStartOfDay(endDate.plusDays(1))
                : null;
        Page<Report> reportPage = reportRepository.findByFilters(userId, reportType, startAt, endExclusive, pageable);
        return ReportListResponse.of(reportPage);
    }

    @Override
    public ReportResponse getReport(UUID userId, UUID reportId) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
        if (!report.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return ReportResponse.of(report);
    }

    private Map<String, Object> buildPeriodSummaryComputed(MetacognitionSummary metacognitionSummary) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("metacognition", MetacognitionSummaryDto.from(metacognitionSummary));
        summary.put("psychological_total", metacognitionSummary.getPsychologicalTotal());
        summary.put("observed_total", metacognitionSummary.getObservedTotal());
        summary.put("quality", metacognitionSummary.getQuality());
        summary.put("core_breadth", metacognitionSummary.getCoreBreadth());
        summary.put("full_breadth", metacognitionSummary.getFullBreadth());
        summary.put("confidence", metacognitionSummary.getConfidence());
        summary.put("badge_eligible", metacognitionSummary.isBadgeEligible());
        return summary;
    }
}
