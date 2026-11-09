package com.example.metame_backend.domain.counseling.domain.feedback;

import java.util.List;

/**
 * 피드백 신뢰도와 정책 가중치 갱신 (명세 §67, §68).
 * 신뢰도 초기값: 평가만 0.25, 평가+사유 0.7, 평가+사유+자유 입력 1.0.
 * 갱신: Δw = η × reward × reliability × credit. reward는 GOOD +1, BAD -1이다.
 * credit은 명세에 정의가 없어 사용된 구성 요소에 균등 배분한다. η는 설계 기본값 0.05다.
 * 이 계산은 아직 어떤 정책 가중치에도 연결되지 않았다(§69의 사용자별 학습은 별도 작업).
 */
public final class FeedbackLearning {

    public static final double RELIABILITY_RATING_ONLY = 0.25;
    public static final double RELIABILITY_WITH_REASON = 0.7;
    public static final double RELIABILITY_WITH_TEXT = 1.0;
    public static final double DEFAULT_ETA = 0.05;

    private FeedbackLearning() {}

    public static double reliability(boolean hasReason, boolean hasText) {
        if (hasText) {
            return RELIABILITY_WITH_TEXT;
        }
        return hasReason ? RELIABILITY_WITH_REASON : RELIABILITY_RATING_ONLY;
    }

    public static double reward(FeedbackRating rating) {
        return rating == FeedbackRating.GOOD ? 1.0 : -1.0;
    }

    /** 구성 요소 하나에 돌아가는 가중치 변화. components가 비어 있으면 0이다. */
    public static double delta(double eta, FeedbackRating rating, double reliability, List<String> components,
                               String component) {
        if (components == null || components.isEmpty() || !components.contains(component)) {
            return 0;
        }
        double credit = 1.0 / components.size();
        return eta * reward(rating) * reliability * credit;
    }
}
