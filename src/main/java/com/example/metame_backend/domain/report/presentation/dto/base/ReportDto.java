package com.example.metame_backend.domain.report.presentation.dto.base;

import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public record ReportDto(
        UUID reportId,
        UUID userId,
        ReportType reportType,
        Map<String, Object> content,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDateTime createdAt
) {
    public static ReportDto from(Report report) {
        return new ReportDto(
                report.getReportId(),
                report.getUserId(),
                report.getReportType(),
                report.getContent(),
                report.getPeriodStart(),
                report.getPeriodEnd(),
                report.getCreatedAt()
        );
    }
}
