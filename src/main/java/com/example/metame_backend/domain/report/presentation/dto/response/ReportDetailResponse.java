package com.example.metame_backend.domain.report.presentation.dto.response;

import com.example.metame_backend.domain.report.domain.Report;

import java.time.format.DateTimeFormatter;

public record ReportDetailResponse(
        String reportId,
        String userId,
        String content,
        Double accuracy,
        Boolean nicknameUnlocked,
        String nicknameSelf,
        String nicknameOthers,
        String nicknameAI,
        String createdAt
) {

    public static ReportDetailResponse of(Report report) {
        return new ReportDetailResponse(
                report.getReportId() != null ? report.getReportId().toString() : null,
                report.getUserId() != null ? report.getUserId().toString() : null,
                report.getContent(),
                report.getAccuracy(),
                report.getNicknameUnlocked(),
                report.getNicknameSelf(),
                report.getNicknameOthers(),
                report.getNicknameAI(),
                report.getCreatedAt() != null ? report.getCreatedAt().format(DateTimeFormatter.ISO_DATE_TIME) : null
        );
    }
}
