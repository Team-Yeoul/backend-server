package com.example.metame_backend.domain.metacognition.presentation.dto;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;

import java.util.List;

public record MetacognitionSummaryDto(
        double psychologicalTotal,
        double observedTotal,
        Double quality,
        int coreBreadth,
        int fullBreadth,
        Double confidence,
        boolean badgeEligible,
        List<MetacognitionTagDto> tags
) {
    public static MetacognitionSummaryDto from(MetacognitionSummary summary) {
        return new MetacognitionSummaryDto(
                summary.getPsychologicalTotal(),
                summary.getObservedTotal(),
                summary.getQuality(),
                summary.getCoreBreadth(),
                summary.getFullBreadth(),
                summary.getConfidence(),
                summary.isBadgeEligible(),
                summary.getTags().stream().map(MetacognitionTagDto::from).toList()
        );
    }
}
