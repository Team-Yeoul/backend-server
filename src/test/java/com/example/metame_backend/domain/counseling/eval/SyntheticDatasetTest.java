package com.example.metame_backend.domain.counseling.eval;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SyntheticDatasetTest {

    @Test
    void datasetHasTheSpecScale() {
        List<SyntheticDatasetGenerator.Session> sessions = SyntheticDatasetGenerator.generate();

        assertThat(sessions).hasSize(SyntheticDatasetGenerator.SESSIONS);
        long messages = sessions.stream().mapToLong(s -> s.messages().size()).sum();
        assertThat(messages).isGreaterThanOrEqualTo(2000);
        assertThat(SyntheticDatasetGenerator.TOPICS).hasSize(12);
        assertThat(SyntheticDatasetGenerator.ALIASES).hasSize(4);
        assertThat(SyntheticDatasetGenerator.REFINEMENTS).hasSize(3);
    }

    @Test
    void generationIsDeterministic() {
        var first = SyntheticDatasetGenerator.generate();
        var second = SyntheticDatasetGenerator.generate();

        assertThat(first.get(7).messages().get(10).content()).isEqualTo(second.get(7).messages().get(10).content());
    }

    @Test
    void planttedLabelsMatchTheirSurfaceForms() {
        for (var session : SyntheticDatasetGenerator.generate()) {
            for (var m : session.messages()) {
                if (m.alias() != null) {
                    assertThat(m.content()).contains(m.alias());
                    assertThat(m.topic()).isEqualTo(SyntheticDatasetGenerator.ALIASES.get(m.alias()));
                }
                if (m.refinedFlow() != null) {
                    assertThat(SyntheticDatasetGenerator.REFINEMENTS.get(m.topic())).contains(m.refinedFlow());
                }
            }
        }
    }
}
