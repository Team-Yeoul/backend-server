package com.example.metame_backend.domain.report.presentation.dto.request;

import com.example.metame_backend.domain.report.domain.ReportType;

import java.time.LocalDate;

public record GenerateReportRequest(
        ReportType reportType,
        LocalDate startDate,
        LocalDate endDate
) {
    public ReportType normalizedReportType() {
        return reportType != null ? reportType : ReportType.REPORT_ME;
    }
}
