package com.example.metame_backend.domain.counseling.domain.learning;

import java.util.UUID;

/**
 * 정책 후보의 평가와 승격 판단 (명세 §69 오프라인 평가와 보정).
 * 승격은 표본이 최소 크기 이상이고, 가중 좋음 비율이 기준보다 충분히 높을 때만 한다. 기준값은 설계 기본값이다.
 */
public final class PolicyEvaluation {

    public static final int MIN_SAMPLES = 30;
    public static final double MIN_IMPROVEMENT = 0.05;

    public enum Verdict { PROMOTE, HOLD }

    private PolicyEvaluation() {}

    public static Verdict decide(FeedbackAggregate baseline, FeedbackAggregate candidate) {
        if (candidate.count() < MIN_SAMPLES || baseline.count() < MIN_SAMPLES) {
            return Verdict.HOLD;
        }
        if (Double.isNaN(candidate.weightedGoodRate()) || Double.isNaN(baseline.weightedGoodRate())) {
            return Verdict.HOLD;
        }
        return candidate.weightedGoodRate() - baseline.weightedGoodRate() >= MIN_IMPROVEMENT ? Verdict.PROMOTE : Verdict.HOLD;
    }

    /**
     * A/B 배정: 사용자와 실험 이름으로 안정적인 버킷을 고른다. 같은 사용자는 항상 같은 쪽을 받는다.
     */
    public static int bucket(UUID userId, String experiment, int variants) {
        if (variants <= 0) {
            throw new IllegalArgumentException("variants must be positive");
        }
        int hash = (userId + "|" + experiment).hashCode();
        return Math.floorMod(hash, variants);
    }
}
