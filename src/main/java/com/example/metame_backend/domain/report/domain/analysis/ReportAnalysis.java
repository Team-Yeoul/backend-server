package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class ReportAnalysis {

    private final String summary;
    private final AccuracyGauge accuracyGauge;
    private final ReportComparison reportComparison;
    private final List<NicknameSummary> nicknames;
    private final List<KeywordCluster> keywordClusters;
    private final List<PatternAnalysis> patternAnalyses;
    private final GrowthIndicator growthIndicator;
}
