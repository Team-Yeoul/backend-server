package com.example.metame_backend.domain.metacognition.domain;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class MetacognitionScorer {

    private static final double BADGE_MIN_CONFIDENCE = 0.7;
    private static final double BADGE_MIN_QUALITY = 2.0;
    private static final int BADGE_MIN_CORE_BREADTH = 4;

    private MetacognitionScorer() {
    }

    public static MetacognitionSummary summarize(Collection<MetacognitionTag> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return MetacognitionSummary.empty();
        }

        Map<MetacognitionLens, MetacognitionTag> maxDepthByLens = rawTags.stream()
                .filter(tag -> tag.getDepth() >= 1)
                .collect(Collectors.toMap(
                        MetacognitionTag::getLens,
                        tag -> tag,
                        (left, right) -> Comparator.comparingInt(MetacognitionTag::getDepth).compare(left, right) >= 0
                                ? left
                                : right
                ));

        List<MetacognitionTag> tags = maxDepthByLens.values().stream()
                .sorted(Comparator.comparing(tag -> tag.getLens().ordinal()))
                .toList();
        if (tags.isEmpty()) {
            return MetacognitionSummary.empty();
        }

        double psychologicalTotal = tags.stream().mapToDouble(MetacognitionTag::getPsychologicalScore).sum();
        double observedTotal = tags.stream().mapToDouble(MetacognitionTag::getObservedScore).sum();
        double activeImportanceTotal = tags.stream().mapToDouble(MetacognitionTag::getImportanceWeight).sum();
        double confidenceNumerator = tags.stream()
                .mapToDouble(tag -> tag.getPsychologicalScore() * tag.getReliabilityWeight() * tag.confidenceForScore())
                .sum();

        Double quality = activeImportanceTotal > 0 ? psychologicalTotal / activeImportanceTotal : null;
        Double confidence = psychologicalTotal > 0 ? confidenceNumerator / psychologicalTotal : null;
        int coreBreadth = (int) tags.stream().filter(tag -> tag.getLens().isCoreLens()).count();
        int fullBreadth = tags.size();
        boolean hasDepthTwo = tags.stream().anyMatch(tag -> tag.getDepth() >= 2);
        boolean badgeEligible = confidence != null
                && quality != null
                && confidence >= BADGE_MIN_CONFIDENCE
                && quality >= BADGE_MIN_QUALITY
                && coreBreadth >= BADGE_MIN_CORE_BREADTH
                && hasDepthTwo;

        return MetacognitionSummary.builder()
                .psychologicalTotal(round(psychologicalTotal))
                .observedTotal(round(observedTotal))
                .quality(roundNullable(quality))
                .coreBreadth(coreBreadth)
                .fullBreadth(fullBreadth)
                .confidence(roundNullable(confidence))
                .badgeEligible(badgeEligible)
                .tags(tags)
                .build();
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static Double roundNullable(Double value) {
        return value != null ? round(value) : null;
    }
}
