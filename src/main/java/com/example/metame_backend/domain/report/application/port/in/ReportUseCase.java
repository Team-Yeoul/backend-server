package com.example.metame_backend.domain.report.application.port.in;

import com.example.metame_backend.domain.report.presentation.dto.request.CreateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportDetailResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface ReportUseCase {
    ReportDetailResponse createReport(UUID userId, CreateReportRequest request);
    ReportListResponse listReports(UUID userId, int page, int size, LocalDate startDate, LocalDate endDate);
    ReportDetailResponse getReport(UUID userId, UUID reportId);
}
