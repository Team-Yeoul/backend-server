package com.example.metame_backend.domain.counseling.domain.metacog;

/**
 * 주제별 메타인지 프로필 (명세 §55): M* = λ·M_topic + (1−λ)·M_global.
 * λ는 주제의 관찰량과 신뢰도로 정한다: λ = (관찰 / (관찰 + K)) × 신뢰도. K = 5는 설계 기본값이다.
 */
public final class TopicMetacognition {

    static final double OBSERVATION_HALF = 5.0;

    private TopicMetacognition() {}

    public static double lambda(int topicObservations, double topicConfidence) {
        if (topicObservations <= 0) {
            return 0;
        }
        double saturation = topicObservations / (topicObservations + OBSERVATION_HALF);
        return saturation * Math.max(0, Math.min(1, topicConfidence));
    }

    public static double blend(double topicValue, double globalValue, int topicObservations, double topicConfidence) {
        double lambda = lambda(topicObservations, topicConfidence);
        return lambda * topicValue + (1 - lambda) * globalValue;
    }
}
