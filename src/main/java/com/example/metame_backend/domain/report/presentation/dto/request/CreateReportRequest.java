package com.example.metame_backend.domain.report.presentation.dto.request;

public record CreateReportRequest(
        String content,
        Double accuracy
) {
}
