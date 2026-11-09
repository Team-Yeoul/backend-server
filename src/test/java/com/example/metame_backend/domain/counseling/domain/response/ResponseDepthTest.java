package com.example.metame_backend.domain.counseling.domain.response;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ResponseDepthTest {

    @Test
    void explicitRequestBeatsEverythingBelowIt() {
        ResponseDepth depth = ResponseDepth.resolve(Optional.of(ResponseDepth.BRIEF), Optional.of(ResponseDepth.DETAILED),
                Optional.of(ResponseDepth.DETAILED), Optional.empty(), Optional.empty());

        assertThat(depth).isEqualTo(ResponseDepth.BRIEF);
    }

    @Test
    void lowerPrioritySourcesApplyOnlyWhenHigherOnesAreAbsent() {
        assertThat(ResponseDepth.resolve(Optional.empty(), Optional.empty(), Optional.of(ResponseDepth.DETAILED),
                Optional.empty(), Optional.empty())).isEqualTo(ResponseDepth.DETAILED);
    }

    @Test
    void nothingKnownFallsBackToStandard() {
        assertThat(ResponseDepth.resolve(Optional.empty(), Optional.empty())).isEqualTo(ResponseDepth.FALLBACK);
    }
}
