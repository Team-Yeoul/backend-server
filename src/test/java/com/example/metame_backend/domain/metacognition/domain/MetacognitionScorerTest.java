package com.example.metame_backend.domain.metacognition.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MetacognitionScorerTest {

    @Test
    void summarizesDepthAndBreadthWithImportanceWeights() {
        MetacognitionSummary summary = MetacognitionScorer.summarize(List.of(
                tag(MetacognitionLens.EMOTION, 2),
                tag(MetacognitionLens.STRATEGY_REGULATION, 3),
                tag(MetacognitionLens.VALUE_ALIGNMENT, 2),
                tag(MetacognitionLens.SYSTEM_ATTRIBUTION, 2)
        ));

        assertThat(summary.getPsychologicalTotal()).isEqualTo(10.1);
        assertThat(summary.getCoreBreadth()).isEqualTo(4);
        assertThat(summary.getFullBreadth()).isEqualTo(4);
        assertThat(summary.getQuality()).isEqualTo(2.3);
    }

    @Test
    void keepsOnlyMaxDepthPerLens() {
        MetacognitionSummary summary = MetacognitionScorer.summarize(List.of(
                tag(MetacognitionLens.EMOTION, 1),
                tag(MetacognitionLens.EMOTION, 3)
        ));

        assertThat(summary.getTags()).hasSize(1);
        assertThat(summary.getTags().get(0).getDepth()).isEqualTo(3);
        assertThat(summary.getPsychologicalTotal()).isEqualTo(2.7);
    }

    private MetacognitionTag tag(MetacognitionLens lens, int depth) {
        return MetacognitionTag.builder()
                .lens(lens)
                .depth(depth)
                .depthReason("test")
                .evidenceSpans(List.of("evidence"))
                .somaticTrigger(false)
                .conflictLenses(List.of())
                .tieBreakRule(null)
                .llmConfidence(0.9)
                .calibratedConfidence(null)
                .importanceWeight(lens.getImportanceWeight())
                .reliabilityWeight(lens.getReliabilityWeight())
                .psychologicalScore(depth * lens.getImportanceWeight())
                .observedScore(depth * lens.getImportanceWeight() * lens.getReliabilityWeight())
                .needsHumanReview(false)
                .build();
    }
}
