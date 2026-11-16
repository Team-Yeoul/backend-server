package com.example.metame_backend.domain.diary.domain;

/**
 * 완료된 트리거 한 건의 부호 있는 편차. 양수는 실제가 예측보다 큼(과소 예측), 음수는 실제가 예측보다 작음(과대 예측).
 * - scorePts / satisfactionPts: 실제 − 예측 (0~100 척도의 점 차이)
 * - timePct: (실제 − 예측) / max(예측, 1) × 100 (예측 대비 상대 오차, 0 나눗셈 방지)
 */
public record MetacogDeviation(double scorePts, double timePct, double satisfactionPts) {

    public static MetacogDeviation of(MetacogTrigger trigger) {
        double scorePts = trigger.getActualScore() - trigger.getPredictedScore();
        double timePct = (trigger.getActualTimeMin() - trigger.getPredictedTimeMin())
                / Math.max(trigger.getPredictedTimeMin(), 1.0) * 100.0;
        double satisfactionPts = trigger.getActualSatisfaction() - trigger.getPredictedSatisfaction();
        return new MetacogDeviation(scorePts, timePct, satisfactionPts);
    }

    public static MetacogDeviation zero() {
        return new MetacogDeviation(0.0, 0.0, 0.0);
    }

    public double valueOf(MetacogMetric metric) {
        return switch (metric) {
            case SCORE -> scorePts;
            case TIME -> timePct;
            case SATISFACTION -> satisfactionPts;
        };
    }
}
