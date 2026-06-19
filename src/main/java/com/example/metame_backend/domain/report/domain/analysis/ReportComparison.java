package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ReportComparison {

    private final String dayZeroSummary;
    private final String currentSummary;
    private final String deltaSummary;
    private final boolean unlocked;

    public boolean hasImproved() {
        return deltaSummary != null && !deltaSummary.isBlank() && deltaSummary.contains("증가");
    }
}
