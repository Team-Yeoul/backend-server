package com.example.metame_backend.domain.counseling.domain.learning;

import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackLearning;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FeedbackLearningLoopTest {

    private FeedbackAggregate.Sample sample(FeedbackRating rating, boolean withReason) {
        List<FeedbackReason> reasons = withReason ? List.of(FeedbackReason.TOO_LONG) : List.of();
        return new FeedbackAggregate.Sample(rating, FeedbackLearning.reliability(withReason, false), reasons);
    }

    @Test
    void weightedGoodRateCountsReliableFeedbackMore() {
        // 좋음 1건(신뢰도 0.7)과 나쁨 1건(신뢰도 0.25)
        FeedbackAggregate a = FeedbackAggregate.of(List.of(
                sample(FeedbackRating.GOOD, true), sample(FeedbackRating.BAD, false)));

        assertThat(a.count()).isEqualTo(2);
        assertThat(a.weightedGoodRate()).isCloseTo(0.7 / (0.7 + 0.25), within(1e-9));
        assertThat(a.reasonCounts()).containsEntry(FeedbackReason.TOO_LONG, 1);
    }

    @Test
    void noFeedbackHasNoRate() {
        assertThat(FeedbackAggregate.of(List.of()).weightedGoodRate()).isNaN();
    }

    @Test
    void promotionNeedsEnoughSamplesAndAClearImprovement() {
        List<FeedbackAggregate.Sample> base = new ArrayList<>();
        List<FeedbackAggregate.Sample> better = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            base.add(sample(i < 12 ? FeedbackRating.GOOD : FeedbackRating.BAD, false));
            better.add(sample(i < 20 ? FeedbackRating.GOOD : FeedbackRating.BAD, false));
        }
        FeedbackAggregate baseline = FeedbackAggregate.of(base);
        FeedbackAggregate candidate = FeedbackAggregate.of(better);

        assertThat(PolicyEvaluation.decide(baseline, candidate)).isEqualTo(PolicyEvaluation.Verdict.PROMOTE);
    }

    @Test
    void smallSamplesOrSmallGainsAreHeld() {
        FeedbackAggregate small = FeedbackAggregate.of(List.of(sample(FeedbackRating.GOOD, false)));
        assertThat(PolicyEvaluation.decide(small, small)).isEqualTo(PolicyEvaluation.Verdict.HOLD);

        List<FeedbackAggregate.Sample> same = new ArrayList<>();
        for (int i = 0; i < 30; i++) same.add(sample(i % 2 == 0 ? FeedbackRating.GOOD : FeedbackRating.BAD, false));
        FeedbackAggregate a = FeedbackAggregate.of(same);
        assertThat(PolicyEvaluation.decide(a, a)).isEqualTo(PolicyEvaluation.Verdict.HOLD);
    }

    @Test
    void bucketIsStableForOneUserAndExperimentAndWithinRange() {
        UUID user = UUID.randomUUID();
        int first = PolicyEvaluation.bucket(user, "reply-depth-v2", 2);

        assertThat(PolicyEvaluation.bucket(user, "reply-depth-v2", 2)).isEqualTo(first);
        assertThat(first).isBetween(0, 1);
    }
}
