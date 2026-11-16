package com.example.metame_backend.domain.diary.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("MetacogDeviationAnalyzer 단위 테스트")
class MetacogDeviationAnalyzerTest {

    private static MetacogTrigger completed(double predTime, double actTime, double predScore, double actScore) {
        return MetacogTrigger.builder()
                .predictedScore(predScore)
                .predictedTimeMin(predTime)
                .predictedSatisfaction(70.0)
                .build()
                .submitResult(actScore, actTime, 70.0);
    }

    @Nested
    @DisplayName("편차 계산 (MetacogDeviation)")
    class DeviationOf {

        @Test
        @DisplayName("점수는 실제 − 예측, 시간은 예측 대비 상대 오차(%)로 계산한다")
        void signedValues() {
            MetacogDeviation d = MetacogDeviation.of(completed(60.0, 75.0, 80.0, 90.0));

            assertThat(d.scorePts()).isEqualTo(10.0);
            assertThat(d.timePct()).isEqualTo(25.0);
            assertThat(d.satisfactionPts()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("예측 시간이 0이면 1분으로 나눠 0 나눗셈을 피한다")
        void zeroPredictedTime_usesFloorDenominator() {
            MetacogDeviation d = MetacogDeviation.of(completed(0.0, 5.0, 80.0, 80.0));

            assertThat(d.timePct()).isEqualTo(500.0);
        }
    }

    @Nested
    @DisplayName("누적 평균 (cumulativeAverages)")
    class CumulativeAverages {

        @Test
        @DisplayName("각 시점까지의 부호 있는 편차 평균을 반환한다")
        void runningMean() {
            List<MetacogDeviation> devs = List.of(
                    new MetacogDeviation(10.0, 20.0, -10.0),
                    new MetacogDeviation(-10.0, 0.0, -30.0));

            List<MetacogDeviation> result = MetacogDeviationAnalyzer.cumulativeAverages(devs);

            assertThat(result.get(0)).isEqualTo(new MetacogDeviation(10.0, 20.0, -10.0));
            assertThat(result.get(1)).isEqualTo(new MetacogDeviation(0.0, 10.0, -20.0));
        }
    }

    @Nested
    @DisplayName("패턴 감지 (detectPatterns)")
    class DetectPatterns {

        private List<MetacogDeviation> repeat(MetacogDeviation d, int times) {
            List<MetacogDeviation> list = new ArrayList<>();
            for (int i = 0; i < times; i++) list.add(d);
            return list;
        }

        @Test
        @DisplayName("같은 방향이 최근 5회 중 3회 이상이면 패턴이다")
        void threeOfFive_isPattern() {
            List<MetacogDeviation> devs = new ArrayList<>();
            devs.add(new MetacogDeviation(-5.0, 0.0, 0.0));
            devs.add(new MetacogDeviation(5.0, 0.0, 0.0));
            devs.add(new MetacogDeviation(-5.0, 0.0, 0.0));
            devs.add(new MetacogDeviation(-5.0, 0.0, 0.0));
            devs.add(new MetacogDeviation(5.0, 0.0, 0.0));

            List<MetacogPattern> patterns = MetacogDeviationAnalyzer.detectPatterns(devs);

            assertThat(patterns).containsExactly(
                    new MetacogPattern(MetacogMetric.SCORE, DeviationDirection.OVER_PREDICTED, 3, 5));
        }

        @Test
        @DisplayName("최근 5회 창 밖의 오래된 편차는 패턴 계산에 포함하지 않는다")
        void onlyLastWindowCounts() {
            List<MetacogDeviation> devs = new ArrayList<>(repeat(new MetacogDeviation(-5.0, 0.0, 0.0), 10));
            devs.addAll(repeat(new MetacogDeviation(5.0, 0.0, 0.0), 5));

            List<MetacogPattern> patterns = MetacogDeviationAnalyzer.detectPatterns(devs);

            assertThat(patterns).containsExactly(
                    new MetacogPattern(MetacogMetric.SCORE, DeviationDirection.UNDER_PREDICTED, 5, 5));
        }

        @Test
        @DisplayName("편차가 0이면 어느 방향에도 세지 않는다")
        void zeroDeviation_isNotCounted() {
            List<MetacogDeviation> devs = repeat(new MetacogDeviation(0.0, 0.0, 0.0), 5);

            assertThat(MetacogDeviationAnalyzer.detectPatterns(devs)).isEmpty();
        }

        @Test
        @DisplayName("데이터가 5회 미만이면 있는 만큼만 창으로 사용한다")
        void fewerThanWindow_usesAvailable() {
            List<MetacogDeviation> devs = repeat(new MetacogDeviation(0.0, 12.0, 0.0), 3);

            List<MetacogPattern> patterns = MetacogDeviationAnalyzer.detectPatterns(devs);

            assertThat(patterns).containsExactly(
                    new MetacogPattern(MetacogMetric.TIME, DeviationDirection.UNDER_PREDICTED, 3, 3));
        }
    }
}
