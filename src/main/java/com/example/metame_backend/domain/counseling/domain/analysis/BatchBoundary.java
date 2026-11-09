package com.example.metame_backend.domain.counseling.domain.analysis;

/**
 * 배치 경계 점수 (명세 §19).
 * BoundaryScore = 0.55 × SemanticMass × SemanticDrift + 0.25 × IntentShift + 0.10 × TimeGap + 0.10 × TransitionSignal
 * 0.40 이하는 현재 배치 유지, 0.65 이상은 새 배치, 그 사이는 경량 판단(JUDGE)이다. 임계값은 운영 데이터로 조정한다.
 */
public final class BatchBoundary {

    public static final double CONTINUE_AT_OR_BELOW = 0.40;
    public static final double NEW_BATCH_AT_OR_ABOVE = 0.65;
    static final double MINUTES_PER_DAY = 1440;

    public enum Decision { CONTINUE, JUDGE, NEW_BATCH }

    private BatchBoundary() {}

    /** TimeGap = min(log(1 + 분) / log(1 + 1440), 1). */
    public static double timeGap(long gapMinutes) {
        if (gapMinutes <= 0) {
            return 0;
        }
        return Math.min(Math.log(1 + gapMinutes) / Math.log(1 + MINUTES_PER_DAY), 1);
    }

    public static double score(double semanticMass, double semanticDrift, double intentShift, double timeGap,
                               double transitionSignal) {
        return 0.55 * clamp01(semanticMass) * clamp01(semanticDrift)
                + 0.25 * clamp01(intentShift)
                + 0.10 * clamp01(timeGap)
                + 0.10 * clamp01(transitionSignal);
    }

    public static Decision decide(double score) {
        if (score >= NEW_BATCH_AT_OR_ABOVE) {
            return Decision.NEW_BATCH;
        }
        if (score <= CONTINUE_AT_OR_BELOW) {
            return Decision.CONTINUE;
        }
        return Decision.JUDGE;
    }

    private static double clamp01(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }
}
