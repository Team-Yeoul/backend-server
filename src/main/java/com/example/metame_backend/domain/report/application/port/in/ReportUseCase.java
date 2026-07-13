package com.example.metame_backend.domain.report.application.port.in;

import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.presentation.dto.request.GenerateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface ReportUseCase {
    ReportResponse createReport(UUID userId, GenerateReportRequest request);
    ReportListResponse listReports(UUID userId, ReportType reportType, int page, int size, LocalDate startDate, LocalDate endDate);
    ReportResponse getReport(UUID userId, UUID reportId);
}
