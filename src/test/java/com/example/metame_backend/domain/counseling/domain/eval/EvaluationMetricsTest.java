package com.example.metame_backend.domain.counseling.domain.eval;

import com.example.metame_backend.domain.counseling.domain.eval.EvaluationMetrics.Prediction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class EvaluationMetricsTest {

    @Test
    void precisionRecallAndF1() {
        double p = EvaluationMetrics.precision(8, 2);
        double r = EvaluationMetrics.recall(8, 4);
        assertThat(p).isCloseTo(0.8, within(1e-9));
        assertThat(r).isCloseTo(8.0 / 12, within(1e-9));
        assertThat(EvaluationMetrics.f1(p, r)).isCloseTo(2 * 0.8 * (8.0 / 12) / (0.8 + 8.0 / 12), within(1e-9));
    }

    @Test
    void emptyDenominatorsGiveZeroNotNaN() {
        assertThat(EvaluationMetrics.precision(0, 0)).isZero();
        assertThat(EvaluationMetrics.recall(0, 0)).isZero();
        assertThat(EvaluationMetrics.f1(0, 0)).isZero();
        assertThat(EvaluationMetrics.accuracy(0, 0)).isZero();
    }

    @Test
    void perfectlyCalibratedPredictionsHaveZeroError() {
        // 신뢰도 0.9 예측 열 개 중 아홉 개가 맞았다
        List<Prediction> predictions = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) predictions.add(new Prediction(0.9, true));
        predictions.add(new Prediction(0.9, false));

        assertThat(EvaluationMetrics.expectedCalibrationError(predictions)).isCloseTo(0.0, within(1e-9));
    }

    @Test
    void overconfidenceShowsAsCalibrationError() {
        List<Prediction> predictions = List.of(new Prediction(0.9, false), new Prediction(0.9, false));

        assertThat(EvaluationMetrics.expectedCalibrationError(predictions)).isCloseTo(0.9, within(1e-9));
    }
}
