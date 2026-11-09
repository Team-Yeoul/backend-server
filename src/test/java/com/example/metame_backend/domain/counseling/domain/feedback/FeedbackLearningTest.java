package com.example.metame_backend.domain.counseling.domain.feedback;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FeedbackLearningTest {

    @Test
    void reliabilityFollowsTheSpecLevels() {
        assertThat(FeedbackLearning.reliability(false, false)).isEqualTo(0.25);
        assertThat(FeedbackLearning.reliability(true, false)).isEqualTo(0.7);
        assertThat(FeedbackLearning.reliability(true, true)).isEqualTo(1.0);
        assertThat(FeedbackLearning.reliability(false, true)).isEqualTo(1.0);
    }

    @Test
    void badFeedbackPushesTheComponentsDown() {
        double good = FeedbackLearning.delta(0.05, FeedbackRating.GOOD, 1.0, List.of("depth", "tone"), "depth");
        double bad = FeedbackLearning.delta(0.05, FeedbackRating.BAD, 1.0, List.of("depth", "tone"), "depth");

        assertThat(good).isCloseTo(0.025, within(1e-9));
        assertThat(bad).isCloseTo(-0.025, within(1e-9));
    }

    @Test
    void componentNotUsedInTheResponseGetsNoChange() {
        assertThat(FeedbackLearning.delta(0.05, FeedbackRating.GOOD, 1.0, List.of("depth"), "tone")).isZero();
        assertThat(FeedbackLearning.delta(0.05, FeedbackRating.GOOD, 1.0, List.of(), "depth")).isZero();
    }
}
