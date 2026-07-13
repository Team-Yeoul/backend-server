package com.example.metame_backend.domain.report.application.service;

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
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService implements ReportUseCase {

    private final ReportRepositoryPort reportRepository;
    private final ReportAIPort reportAIPort;
    private final MetacognitionAnalysisService metacognitionAnalysisService;
    private final ObjectiveCatalogPolicy objectiveCatalogPolicy;

    @Override
    @Transactional
    public ReportResponse createReport(UUID userId, GenerateReportRequest request) {
        if (request.targetEndDate().isBefore(request.targetStartDate())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        }
        if (reportRepository.existsByUserIdAndReportTypeAndTargetStartDateAndTargetEndDate(
                userId,
                request.reportType(),
                request.targetStartDate(),
                request.targetEndDate()
        )) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
        }

        MetacognitionSummary metacognitionSummary = metacognitionAnalysisService.getUserSummary(
                userId,
                request.targetStartDate(),
                request.targetEndDate()
        );
        Map<String, Object> objectiveCatalog = Map.of(
                "badge_gate_passed", metacognitionSummary.isBadgeEligible(),
                "monster_candidates", objectiveCatalogPolicy.recommendMonsters(metacognitionSummary)
        );
        Map<String, Object> content = reportAIPort.generateReportContent(
                request.reportType(),
                request.targetStartDate(),
                request.targetEndDate(),
                buildPeriodSummaryComputed(metacognitionSummary),
                objectiveCatalog
        );
        Report report = Report.builder()
                .userId(userId)
                .reportType(request.reportType())
                .targetStartDate(request.targetStartDate())
                .targetEndDate(request.targetEndDate())
                .content(content)
                .accuracy(0.0)
                .nicknameUnlocked(false)
                .dayZeroUnlocked(false)
                .createdAt(LocalDateTime.now())
                .build();

        report = reportRepository.save(report);
        log.info("Report created: userId={}, reportId={}", userId, report.getReportId());
        return ReportResponse.of(report);
    }

    @Override
    public ReportListResponse listReports(UUID userId, ReportType reportType, int page, int size, LocalDate startDate, LocalDate endDate) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage - 1, safeSize);

        Page<Report> reportPage;
        if (startDate != null || endDate != null) {
            LocalDateTime startAt = startDate != null ? startDate.atStartOfDay() : LocalDateTime.of(2000,1,1,0,0);
            LocalDateTime endAt = endDate != null ? endDate.atTime(LocalTime.MAX) : LocalDateTime.now();
            reportPage = reportRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, startAt, endAt, pageable);
        } else if (reportType != null) {
            reportPage = reportRepository.findByUserIdAndReportTypeOrderByCreatedAtDesc(userId, reportType, pageable);
        } else {
            reportPage = reportRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }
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
