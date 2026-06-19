package com.example.metame_backend.domain.report.application.service;

import com.example.metame_backend.domain.report.application.port.in.ReportUseCase;
import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.presentation.dto.request.CreateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportDetailResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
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
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService implements ReportUseCase {

    private final ReportRepositoryPort reportRepository;

    @Override
    @Transactional
    public ReportDetailResponse createReport(UUID userId, CreateReportRequest request) {
        if (reportRepository.existsByUserIdAndCreatedAtDate(userId, LocalDate.now())) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
        }

        Double accuracy = request.accuracy() != null ? request.accuracy() : 0.0;
        Report report = Report.builder()
                .userId(userId)
                .content(request.content())
                .accuracy(accuracy)
                .nicknameUnlocked(accuracy >= 80.0)
                .dayZeroUnlocked(false)
                .createdAt(LocalDateTime.now())
                .build();

        report = reportRepository.save(report);
        log.info("Report created: userId={}, reportId={}", userId, report.getReportId());
        return ReportDetailResponse.of(report);
    }

    @Override
    public ReportListResponse listReports(UUID userId, int page, int size, LocalDate startDate, LocalDate endDate) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage - 1, safeSize);

        Page<Report> reportPage;
        if (startDate != null || endDate != null) {
            LocalDateTime startAt = startDate != null ? startDate.atStartOfDay() : LocalDateTime.of(2000,1,1,0,0);
            LocalDateTime endAt = endDate != null ? endDate.atTime(LocalTime.MAX) : LocalDateTime.now();
            reportPage = reportRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, startAt, endAt, pageable);
        } else {
            reportPage = reportRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }
        return ReportListResponse.of(reportPage);
    }

    @Override
    public ReportDetailResponse getReport(UUID userId, UUID reportId) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
        if (!report.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return ReportDetailResponse.of(report);
    }
}
