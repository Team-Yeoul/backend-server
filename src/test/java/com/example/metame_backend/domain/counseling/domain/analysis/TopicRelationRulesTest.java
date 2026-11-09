package com.example.metame_backend.domain.counseling.domain.analysis;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TopicRelationRulesTest {

    @Test
    void symmetricRelationIsStoredInCanonicalOrder() {
        UUID small = new UUID(0, 1);
        UUID big = new UUID(0, 2);

        var forward = TopicRelationRules.canonical(small, big, RelationType.RELATED);
        var backward = TopicRelationRules.canonical(big, small, RelationType.RELATED);

        assertThat(forward).isEqualTo(backward);
        assertThat(forward.from()).isEqualTo(small);
    }

    @Test
    void directedRelationKeepsItsDirection() {
        UUID a = new UUID(0, 1);
        UUID b = new UUID(0, 2);

        assertThat(TopicRelationRules.canonical(b, a, RelationType.INFLUENCES).from()).isEqualTo(b);
        assertThat(TopicRelationRules.canonical(a, b, RelationType.INFLUENCES).from()).isEqualTo(a);
    }

    @Test
    void tensionIsSymmetricToo() {
        UUID a = new UUID(0, 9);
        UUID b = new UUID(0, 3);
        assertThat(TopicRelationRules.canonical(a, b, RelationType.TENSION_WITH).from()).isEqualTo(b);
    }

    @Test
    void selfRelationIsRejected() {
        UUID a = UUID.randomUUID();
        assertThatThrownBy(() -> TopicRelationRules.canonical(a, a, RelationType.RELATED))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void directedAndSymmetricAreDistinguished() {
        UUID a = new UUID(0, 1);
        UUID b = new UUID(0, 2);
        // INFLUENCES는 양방향이 다른 의미이므로 a→b와 b→a 둘 다 남는다
        assertThat(TopicRelationRules.canonical(a, b, RelationType.INFLUENCES))
                .isNotEqualTo(TopicRelationRules.canonical(b, a, RelationType.INFLUENCES));
    }

    @Test
    void subtopicCycleIsDetected() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        var edges = List.of(
                new TopicRelationRules.Edge(a, b, RelationType.SUBTOPIC),
                new TopicRelationRules.Edge(b, c, RelationType.SUBTOPIC));

        // c→a는 a→b→c→a 순환
        assertThat(TopicRelationRules.wouldCreateSubtopicCycle(edges, c, a)).isTrue();
        // a→c는 순환이 아니다 (이미 a가 c의 상위)
        assertThat(TopicRelationRules.wouldCreateSubtopicCycle(edges, a, c)).isFalse();
    }

    @Test
    void selfSubtopicIsACycle() {
        UUID a = UUID.randomUUID();
        assertThat(TopicRelationRules.wouldCreateSubtopicCycle(List.of(), a, a)).isTrue();
    }

    @Test
    void nonSubtopicEdgesDoNotCountTowardCycles() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        var edges = List.of(new TopicRelationRules.Edge(a, b, RelationType.INFLUENCES));

        assertThat(TopicRelationRules.wouldCreateSubtopicCycle(edges, b, a)).isFalse();
    }
}
