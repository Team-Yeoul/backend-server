package com.example.metame_backend.domain.metacognition.domain;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class MetacognitionTag {

    private final MetacognitionLens lens;
    private final int depth;
    private final String depthReason;
    private final List<String> evidenceSpans;
    private final boolean somaticTrigger;
    private final List<MetacognitionLens> conflictLenses;
    private final String tieBreakRule;
    private final double llmConfidence;
    private final Double calibratedConfidence;
    private final double importanceWeight;
    private final double reliabilityWeight;
    private final double psychologicalScore;
    private final double observedScore;
    private final boolean needsHumanReview;

    public double confidenceForScore() {
        return calibratedConfidence != null ? calibratedConfidence : llmConfidence;
    }
}
