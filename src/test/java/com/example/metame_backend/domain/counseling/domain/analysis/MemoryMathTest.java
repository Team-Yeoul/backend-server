package com.example.metame_backend.domain.counseling.domain.analysis;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class MemoryMathTest {

    @Nested
    class Weight {

        @Test
        void weightIsProductOfThreeFactors() {
            assertThat(MemoryMath.evidenceWeight(1.0, 0.5, 0.5)).isCloseTo(0.25, within(1e-9));
        }

        @Test
        void factorsAreClampedToZeroAndOne() {
            assertThat(MemoryMath.evidenceWeight(2.0, 1.5, 1.0)).isEqualTo(1.0);
            assertThat(MemoryMath.evidenceWeight(-1.0, 0.5, 1.0)).isEqualTo(0.0);
        }

        @Test
        void nanIsTreatedAsZero() {
            assertThat(MemoryMath.evidenceWeight(Double.NaN, 1.0, 1.0)).isEqualTo(0.0);
        }
    }

    @Nested
    class Independence {

        @Test
        void firstEvidenceInGroupIsFullWeight() {
            assertThat(MemoryMath.independenceFactor(0)).isEqualTo(1.0);
        }

        @Test
        void repeatedEvidenceInSameEventIsDiminished() {
            assertThat(MemoryMath.independenceFactor(1)).isEqualTo(0.5);
            assertThat(MemoryMath.independenceFactor(3)).isEqualTo(0.25);
        }

        @Test
        void negativeCountIsRejected() {
            assertThatThrownBy(() -> MemoryMath.independenceFactor(-1)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void sameEventTenTimesAddsLessThanOneFullEvidence() {
            double total = 0;
            for (int k = 0; k < 10; k++) {
                total += MemoryMath.independenceFactor(k);
            }
            // 같은 사건 10번 반복 = 조화수 H10 ≈ 2.93. 독립 근거 10개(=10)보다 훨씬 작아야 한다.
            assertThat(total).isLessThan(3.0);
        }
    }

    @Nested
    class Confidence {

        @Test
        void noEvidenceGivesHalf() {
            assertThat(MemoryMath.confidence(0, 0)).isEqualTo(0.5);
        }

        @Test
        void supportRaisesAndOpposeLowers() {
            assertThat(MemoryMath.confidence(2, 0)).isCloseTo(3.0 / 4.0, within(1e-9));
            assertThat(MemoryMath.confidence(0, 2)).isCloseTo(1.0 / 4.0, within(1e-9));
        }

        @Test
        void equalWeightsCancelOut() {
            assertThat(MemoryMath.confidence(1.5, 1.5)).isCloseTo(0.5, within(1e-9));
        }

        @Test
        void negativeWeightsAreRejected() {
            assertThatThrownBy(() -> MemoryMath.confidence(-1, 0)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Currentness {

        @Test
        void brandNewInsightIsFullyCurrent() {
            assertThat(MemoryMath.currentness(0)).isEqualTo(1.0);
        }

        @Test
        void futureTimestampIsTreatedAsNow() {
            assertThat(MemoryMath.currentness(-10)).isEqualTo(1.0);
        }

        @Test
        void powerLawWithDecayHalfAtThreeDays() {
            // (1 + 3)^(-0.5) = 0.5
            assertThat(MemoryMath.currentness(3)).isCloseTo(0.5, within(1e-9));
        }

        @Test
        void currentnessDecaysMonotonically() {
            assertThat(MemoryMath.currentness(30)).isLessThan(MemoryMath.currentness(7));
            assertThat(MemoryMath.currentness(7)).isLessThan(MemoryMath.currentness(0));
        }

        @Test
        void decayIsSlowerThanExponentialForLongAges() {
            // 멱법칙은 같은 시간에서 지수 감쇠보다 천천히 줄어든다 (장기 기억 특성)
            assertThat(MemoryMath.currentness(365)).isGreaterThan(0.04);
        }
    }

    @Nested
    class Stability {

        @Test
        void noSupportIsZero() {
            assertThat(MemoryMath.stability(0, 0)).isEqualTo(0.0);
        }

        @Test
        void persistenceSaturatesAtFiveEvidence() {
            assertThat(MemoryMath.stability(5, 5)).isEqualTo(1.0);
            assertThat(MemoryMath.stability(10, 10)).isEqualTo(1.0);
        }

        @Test
        void fewerSessionsLowerTheScore() {
            // 같은 세션에서 5번 = diversity 0.2
            assertThat(MemoryMath.stability(5, 1)).isCloseTo(0.2, within(1e-9));
        }

        @Test
        void singleEvidenceIsLowPersistence() {
            assertThat(MemoryMath.stability(1, 1)).isCloseTo(0.2, within(1e-9));
        }
    }

    @Nested
    class Status {

        @Test
        void activeWithoutOpposition() {
            assertThat(MemoryMath.statusFor(1.0, 0)).isEqualTo(InsightStatus.ACTIVE);
        }

        @Test
        void contestedWhenOpposingWeightReachesSupport() {
            assertThat(MemoryMath.statusFor(1.0, 1.0)).isEqualTo(InsightStatus.CONTESTED);
            assertThat(MemoryMath.statusFor(1.0, 1.5)).isEqualTo(InsightStatus.CONTESTED);
        }

        @Test
        void stillActiveWhenSupportOutweighsSlightly() {
            assertThat(MemoryMath.statusFor(1.0, 0.5)).isEqualTo(InsightStatus.ACTIVE);
        }

        @Test
        void noEvidenceIsActive() {
            assertThat(MemoryMath.statusFor(0, 0)).isEqualTo(InsightStatus.ACTIVE);
        }
    }
}
