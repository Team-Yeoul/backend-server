package com.example.metame_backend.domain.counseling.domain.analysis;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class BatchBoundaryTest {

    @Test
    void timeGapGrowsLogarithmicallyAndCapsAtOneDay() {
        assertThat(BatchBoundary.timeGap(0)).isZero();
        assertThat(BatchBoundary.timeGap(30)).isCloseTo(Math.log(31) / Math.log(1441), within(1e-9));
        assertThat(BatchBoundary.timeGap(1440)).isCloseTo(1.0, within(1e-9));
        assertThat(BatchBoundary.timeGap(100000)).isEqualTo(1.0);
    }

    @Test
    void scoreUsesTheSpecWeights() {
        assertThat(BatchBoundary.score(1, 1, 0, 0, 0)).isCloseTo(0.55, within(1e-9));
        assertThat(BatchBoundary.score(0, 0, 1, 0, 0)).isCloseTo(0.25, within(1e-9));
        assertThat(BatchBoundary.score(0, 0, 0, 1, 0)).isCloseTo(0.10, within(1e-9));
        assertThat(BatchBoundary.score(0, 0, 0, 0, 1)).isCloseTo(0.10, within(1e-9));
    }

    @Test
    void decisionThresholdsFollowTheSpec() {
        assertThat(BatchBoundary.decide(0.40)).isEqualTo(BatchBoundary.Decision.CONTINUE);
        assertThat(BatchBoundary.decide(0.41)).isEqualTo(BatchBoundary.Decision.JUDGE);
        assertThat(BatchBoundary.decide(0.64)).isEqualTo(BatchBoundary.Decision.JUDGE);
        assertThat(BatchBoundary.decide(0.65)).isEqualTo(BatchBoundary.Decision.NEW_BATCH);
    }

    @Test
    void timeAloneNeverReachesTheNewBatchThreshold() {
        // 의미 드리프트가 없으면 시간 간격만으로는 새 배치가 되지 않는다. 그래서 온라인 경로는 크기 상한과 시간 상한을 따로 둔다.
        double onlyTime = BatchBoundary.score(1.0, 0.0, 0.0, BatchBoundary.timeGap(10_000), 0.0);
        assertThat(BatchBoundary.decide(onlyTime)).isNotEqualTo(BatchBoundary.Decision.NEW_BATCH);
    }
}
