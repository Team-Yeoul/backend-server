package com.example.metame_backend.domain.report.presentation.dto.request;

import com.example.metame_backend.domain.report.domain.ReportType;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record CreateReportRequest(
        @NotNull
        ReportType reportType,

        @NotEmpty
        Map<String, Object> content
) {
}
