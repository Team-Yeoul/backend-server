package com.example.metame_backend.domain.report.presentation.dto.response;

import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.presentation.dto.base.ReportDto;

public record ReportResponse(
        ReportDto report
) {
    public static ReportResponse of(Report report) {
        return new ReportResponse(ReportDto.from(report));
    }
}
