package com.example.metame_backend.domain.diary.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("메타인지 트리거 도메인 경계값 테스트")
class MetacogTriggerBoundaryTest {

    private static MetacogTrigger predicted(double score, double time, double sat) {
        return MetacogTrigger.builder().predictedScore(score).predictedTimeMin(time).predictedSatisfaction(sat).build();
    }

    @Nested
    @DisplayName("편차 계산 경계")
    class DeviationBoundaries {

        @ParameterizedTest(name = "예측 {0}분 → 실제 {1}분 이면 시간 편차 {2}%")
        @CsvSource({
                "0, 0, 0",          // 둘 다 0: 편차 0
                "1440, 0, -100",    // 최대 예측을 0분에 끝냄
                "0, 1440, 144000",  // 예측 0분 → 분모 1로 보정
                "0.5, 0, -50",      // 0 < 예측 < 1: 분모 1로 보정
                "60, 60, 0",        // 동일: 0
                "1, 2, 100"         // 두 배
        })
        void timePctBoundaries(double predictedTime, double actualTime, double expectedPct) {
            MetacogTrigger t = predicted(50, predictedTime, 50).submitResult(50, actualTime, 50);

            assertThat(MetacogDeviation.of(t).timePct()).isCloseTo(expectedPct, within(1e-9));
        }

        @Test
        @DisplayName("점수 0 ↔ 100 극단값의 편차는 ±100점이다")
        void scoreExtremes() {
            MetacogDeviation low = MetacogDeviation.of(predicted(0, 60, 70).submitResult(100, 60, 70));
            MetacogDeviation high = MetacogDeviation.of(predicted(100, 60, 70).submitResult(0, 60, 70));

            assertThat(low.scorePts()).isEqualTo(100.0);
            assertThat(high.scorePts()).isEqualTo(-100.0);
        }

        @Test
        @DisplayName("결과 입력 시 MAE는 절댓값이고 상태는 COMPLETED다")
        void submitResultStoresAbsoluteMaeAndCompletes() {
            MetacogTrigger t = predicted(80, 60, 70).submitResult(70, 75, 90);

            assertThat(t.getMaeScore()).isEqualTo(10.0);
            assertThat(t.getMaeTime()).isEqualTo(15.0);
            assertThat(t.getMaeSatisfaction()).isEqualTo(20.0);
            assertThat(t.getStatus()).isEqualTo(TriggerStatus.COMPLETED);
            assertThat(t.hasActualResult()).isTrue();
        }

        @Test
        @DisplayName("빌더 기본 상태는 PREDICTED다(null 상태로 저장되지 않음)")
        void defaultStatusIsPredicted() {
            assertThat(predicted(1, 1, 1).getStatus()).isEqualTo(TriggerStatus.PREDICTED);
            assertThat(predicted(1, 1, 1).isCompleted()).isFalse();
        }

        @Test
        @DisplayName("결과 입력 후 원본 객체는 변하지 않는다(불변성)")
        void submitResultIsImmutable() {
            MetacogTrigger original = predicted(80, 60, 70);
            original.submitResult(10, 10, 10);

            assertThat(original.getStatus()).isEqualTo(TriggerStatus.PREDICTED);
            assertThat(original.getActualScore()).isNull();
        }
    }

    @Nested
    @DisplayName("패턴·누적 경계")
    class PatternBoundaries {

        @Test
        @DisplayName("빈 이력이면 패턴과 누적 결과가 모두 비어 있다")
        void emptyHistory() {
            assertThat(MetacogDeviationAnalyzer.detectPatterns(List.of())).isEmpty();
            assertThat(MetacogDeviationAnalyzer.cumulativeAverages(List.of())).isEmpty();
        }

        @Test
        @DisplayName("1건만 있으면 패턴이 없다(최소 3회)")
        void singleItemNoPattern() {
            List<MetacogDeviation> one = List.of(new MetacogDeviation(10, 10, 10));

            assertThat(MetacogDeviationAnalyzer.detectPatterns(one)).isEmpty();
        }

        @Test
        @DisplayName("창 크기 5에서 정확히 3회는 패턴, 2회는 패턴이 아니다(경계)")
        void exactThresholdBoundary() {
            List<MetacogDeviation> three = List.of(
                    new MetacogDeviation(1, 0, 0), new MetacogDeviation(-1, 0, 0),
                    new MetacogDeviation(1, 0, 0), new MetacogDeviation(-1, 0, 0),
                    new MetacogDeviation(1, 0, 0));
            List<MetacogDeviation> two = List.of(
                    new MetacogDeviation(1, 0, 0), new MetacogDeviation(-1, 0, 0),
                    new MetacogDeviation(1, 0, 0), new MetacogDeviation(-1, 0, 0),
                    new MetacogDeviation(0, 0, 0));

            assertThat(MetacogDeviationAnalyzer.detectPatterns(three)).hasSize(1);
            assertThat(MetacogDeviationAnalyzer.detectPatterns(two)).isEmpty();
        }

        @Test
        @DisplayName("한 지표에서 창 5 안의 방향은 3:2로 나뉘며 임계는 한 방향만 통과한다")
        void bothDirectionsCannotBothPassThreshold() {
            List<MetacogDeviation> mixed = new ArrayList<>();
            for (int i = 0; i < 5; i++) mixed.add(new MetacogDeviation(i % 2 == 0 ? 1 : -1, 0, 0));

            // +1,-1,+1,-1,+1 → 과소(양수) 3회, 과대(음수) 2회 → 임계 통과는 과소 1개뿐
            assertThat(MetacogDeviationAnalyzer.detectPatterns(mixed)).containsExactly(
                    new MetacogPattern(MetacogMetric.SCORE, DeviationDirection.UNDER_PREDICTED, 3, 5));
        }

        @Test
        @DisplayName("100만 건 누적 평균은 부동소수점 오차 1e-6 안에서 정확하다")
        void cumulativePrecisionOverOneMillion() {
            List<MetacogDeviation> devs = new ArrayList<>(1_000_000);
            for (int i = 0; i < 1_000_000; i++) devs.add(new MetacogDeviation(0.1, 0.1, 0.1));

            List<MetacogDeviation> cum = MetacogDeviationAnalyzer.cumulativeAverages(devs);

            assertThat(cum.get(cum.size() - 1).scorePts()).isCloseTo(0.1, within(1e-6));
        }

        @Test
        @DisplayName("100만 건 이력에서도 패턴은 최근 5회 창만 본다")
        void patternOnlyUsesLastWindowAtScale() {
            List<MetacogDeviation> devs = new ArrayList<>(Collections.nCopies(1_000_000, new MetacogDeviation(-5, 0, 0)));
            devs.addAll(List.of(new MetacogDeviation(5, 0, 0), new MetacogDeviation(5, 0, 0),
                    new MetacogDeviation(5, 0, 0), new MetacogDeviation(5, 0, 0), new MetacogDeviation(5, 0, 0)));

            List<MetacogPattern> patterns = MetacogDeviationAnalyzer.detectPatterns(devs);

            assertThat(patterns).containsExactly(
                    new MetacogPattern(MetacogMetric.SCORE, DeviationDirection.UNDER_PREDICTED, 5, 5));
        }
    }
}
