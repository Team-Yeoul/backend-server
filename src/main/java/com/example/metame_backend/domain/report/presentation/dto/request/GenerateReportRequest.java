package com.example.metame_backend.domain.report.presentation.dto.request;

import com.example.metame_backend.domain.report.domain.ReportType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record GenerateReportRequest(
        @NotNull
        ReportType reportType,

        @NotNull
        LocalDate targetStartDate,

        @NotNull
        LocalDate targetEndDate
) {
}
