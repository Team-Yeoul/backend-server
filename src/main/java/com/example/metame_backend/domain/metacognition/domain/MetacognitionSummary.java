package com.example.metame_backend.domain.metacognition.domain;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class MetacognitionSummary {

    private final double psychologicalTotal;
    private final double observedTotal;
    private final Double quality;
    private final int coreBreadth;
    private final int fullBreadth;
    private final Double confidence;
    private final boolean badgeEligible;
    private final List<MetacognitionTag> tags;

    public static MetacognitionSummary empty() {
        return MetacognitionSummary.builder()
                .psychologicalTotal(0.0)
                .observedTotal(0.0)
                .quality(null)
                .coreBreadth(0)
                .fullBreadth(0)
                .confidence(null)
                .badgeEligible(false)
                .tags(List.of())
                .build();
    }
}
