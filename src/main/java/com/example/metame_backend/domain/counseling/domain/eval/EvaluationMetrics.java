package com.example.metame_backend.domain.counseling.domain.eval;

import java.util.List;

/** 평가 지표 (명세 §89). 표본이 작으면 결과의 신뢰도가 낮다. */
public final class EvaluationMetrics {

    private EvaluationMetrics() {}

    public static double precision(int truePositive, int falsePositive) {
        return truePositive + falsePositive == 0 ? 0 : (double) truePositive / (truePositive + falsePositive);
    }

    public static double recall(int truePositive, int falseNegative) {
        return truePositive + falseNegative == 0 ? 0 : (double) truePositive / (truePositive + falseNegative);
    }

    public static double f1(double precision, double recall) {
        return precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
    }

    public static double accuracy(int correct, int total) {
        return total == 0 ? 0 : (double) correct / total;
    }

    /**
     * 기대 보정 오차 (Calibration Error, 명세 §89의 Semantic Mass Calibration Error).
     * 신뢰도를 10구간으로 나눠, 구간별 |평균 신뢰도 − 정답률|을 표본 수로 가중 평균한다.
     */
    public static double expectedCalibrationError(List<Prediction> predictions) {
        if (predictions.isEmpty()) {
            return 0;
        }
        double error = 0;
        for (int bin = 0; bin < 10; bin++) {
            final int lower = bin;
            List<Prediction> inBin = predictions.stream()
                    .filter(p -> Math.min(9, (int) Math.floor(clamp01(p.confidence()) * 10)) == lower)
                    .toList();
            if (inBin.isEmpty()) {
                continue;
            }
            double meanConfidence = inBin.stream().mapToDouble(Prediction::confidence).average().orElse(0);
            double accuracy = inBin.stream().filter(Prediction::correct).count() / (double) inBin.size();
            error += (double) inBin.size() / predictions.size() * Math.abs(meanConfidence - accuracy);
        }
        return error;
    }

    public record Prediction(double confidence, boolean correct) {}

    private static double clamp01(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }
}
