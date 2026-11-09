package com.example.metame_backend.domain.counseling.domain.learning;

import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 피드백 집계 (명세 §69 첫 단계). 신뢰도로 가중한 좋음 비율을 구한다.
 * 가중 좋음 비율 = Σ(GOOD의 신뢰도) / Σ(모든 신뢰도). 피드백이 없으면 비율은 null이다.
 */
public record FeedbackAggregate(int count, int good, int bad, double weightedGoodRate,
                                Map<FeedbackReason, Integer> reasonCounts) {

    /** 한 건의 피드백. reliability는 FeedbackLearning.reliability로 구한다. */
    public record Sample(FeedbackRating rating, double reliability, List<FeedbackReason> reasons) {}

    public static FeedbackAggregate of(List<Sample> samples) {
        int good = 0;
        int bad = 0;
        double goodWeight = 0;
        double totalWeight = 0;
        Map<FeedbackReason, Integer> reasons = new EnumMap<>(FeedbackReason.class);
        for (Sample s : samples) {
            if (s.rating() == FeedbackRating.GOOD) {
                good++;
                goodWeight += s.reliability();
            } else {
                bad++;
            }
            totalWeight += s.reliability();
            for (FeedbackReason reason : s.reasons()) {
                reasons.merge(reason, 1, Integer::sum);
            }
        }
        double rate = totalWeight == 0 ? Double.NaN : goodWeight / totalWeight;
        return new FeedbackAggregate(samples.size(), good, bad, rate, reasons);
    }
}
