package com.example.metame_backend.domain.counseling.domain.pragmatic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CandidateScoringTest {

    @Test
    void scoreUsesTheSpecTermsAndSubtractsComplexity() {
        var fit = new CandidateScoring.Fit(1, 1, 1, 1, 1, 1, 0);
        double full = CandidateScoring.score(fit, CandidateScoring.DEFAULT);
        double withComplexity = CandidateScoring.score(
                new CandidateScoring.Fit(1, 1, 1, 1, 1, 1, 1), CandidateScoring.DEFAULT);

        assertThat(full).isCloseTo(1.0, within(1e-9));
        assertThat(full - withComplexity).isCloseTo(CandidateScoring.DEFAULT.complexity(), within(1e-9));
    }

    @Test
    void missingMetacognitiveEvidenceCannotContributeThroughTheGate() {
        var noGate = new CandidateScoring.Fit(0, 0, 0, 0, 0, 1, 0);

        assertThat(CandidateScoring.score(noGate, CandidateScoring.DEFAULT)).isZero();
    }
}
