package com.example.metame_backend.domain.counseling.domain.metacog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MetaGateAndBlendTest {

    @Test
    void gateIsZeroWithoutEvidenceAndSaturatesAtFiveEvidence() {
        assertThat(MetaGate.of(0.9, 0)).isZero();
        assertThat(MetaGate.of(0.9, 5)).isCloseTo(0.9, within(1e-9));
        assertThat(MetaGate.of(0.9, 50)).isCloseTo(0.9, within(1e-9));
        assertThat(MetaGate.of(0.9, 1)).isCloseTo(0.18, within(1e-9));
    }

    @Test
    void topicProfileTakesOverAsItsObservationsGrow() {
        assertThat(TopicMetacognition.blend(1.0, 0.0, 0, 1.0)).isZero();
        double few = TopicMetacognition.blend(1.0, 0.0, 5, 1.0);
        double many = TopicMetacognition.blend(1.0, 0.0, 500, 1.0);
        assertThat(few).isCloseTo(0.5, within(1e-9));
        assertThat(many).isGreaterThan(few);
    }
}
