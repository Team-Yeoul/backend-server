package com.example.metame_backend.domain.report.presentation.dto.response;

import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public record ReportDetailResponse(
        UUID reportId,
        UUID userId,
        ReportType reportType,
        Map<String, Object> content,
        LocalDateTime createdAt
) {

    public static ReportDetailResponse of(ReportEntity report) {
        return new ReportDetailResponse(
                report.getReportId(),
                report.getUserId(),
                report.getReportType(),
                report.getContent(),
                report.getCreatedAt()
        );
    }
}
