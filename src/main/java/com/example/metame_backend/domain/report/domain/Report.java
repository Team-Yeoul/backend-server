package com.example.metame_backend.domain.report.domain;

import com.example.metame_backend.domain.report.domain.analysis.ReportAnalysis;
import com.example.metame_backend.domain.report.domain.analysis.ReportProfile;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
public class Report {

    private final UUID reportId;
    private final UUID userId;
    private final ReportType reportType;
    private final Map<String, Object> content;
    private final LocalDate periodStart;
    private final LocalDate periodEnd;
    private final Double accuracy;
    private final Boolean nicknameUnlocked;
    private final String nicknameSelf;
    private final String nicknameOthers;
    private final String nicknameAI;
    private final Boolean dayZeroUnlocked;
    private final ReportProfile reportProfile;
    private final ReportAnalysis reportAnalysis;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public LocalDate getRecordDate() {
        return createdAt != null ? createdAt.toLocalDate() : null;
    }

    public LocalDate getTargetStartDate() {
        return periodStart;
    }

    public LocalDate getTargetEndDate() {
        return periodEnd;
    }
}
