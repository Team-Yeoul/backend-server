package com.example.metame_backend.domain.report.application.port.out;

import com.example.metame_backend.domain.report.domain.ReportType;

import java.time.LocalDate;
import java.util.Map;

public interface ReportAIPort {

    Map<String, Object> generateReportContent(
            ReportType reportType,
            LocalDate targetStartDate,
            LocalDate targetEndDate,
            Map<String, Object> periodSummaryComputed,
            Map<String, Object> objectiveCatalog
    );
}
