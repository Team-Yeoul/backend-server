package com.example.metame_backend.domain.counseling.domain.analysis;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TopicMergePlannerTest {

    final UUID a = UUID.randomUUID();
    final UUID b = UUID.randomUUID();
    final UUID c = UUID.randomUUID();
    final UUID d = UUID.randomUUID();
    final LocalDateTime now = LocalDateTime.of(2026, 11, 9, 10, 0);

    private TopicRelation rel(UUID from, UUID to, RelationType type) {
        return new TopicRelation(UUID.randomUUID(), from, to, type, 0.8, "요약", "analysis-v1", now);
    }

    @Test
    void mergingATopicIntoItselfChangesNothing() {
        var plan = TopicMergePlanner.plan(a, a, Map.of(), List.of(rel(a, c, RelationType.INFLUENCES)));

        assertThat(plan.isNoop()).isTrue();
        assertThat(plan.relationsToDelete()).isEmpty();
    }

    @Test
    void incomingAndOutgoingRelationsMoveToTheSurvivor() {
        TopicRelation outgoing = rel(b, c, RelationType.INFLUENCES);
        TopicRelation incoming = rel(d, b, RelationType.INFLUENCES);

        var plan = TopicMergePlanner.plan(b, a, Map.of(), List.of(outgoing, incoming));

        assertThat(plan.relationsToDelete()).containsExactlyInAnyOrder(outgoing.relationId(), incoming.relationId());
        assertThat(plan.relationsToAdd()).extracting(r -> r.fromTopicId() + ">" + r.toTopicId())
                .containsExactlyInAnyOrder(a + ">" + c, d + ">" + a);
        assertThat(plan.survivorId()).isEqualTo(a);
        assertThat(plan.mergedId()).isEqualTo(b);
    }

    @Test
    void relationBetweenTheTwoTopicsBecomesSelfAndIsRemoved() {
        TopicRelation between = rel(a, b, RelationType.RELATED);

        var plan = TopicMergePlanner.plan(b, a, Map.of(), List.of(between));

        assertThat(plan.relationsToDelete()).containsExactly(between.relationId());
        assertThat(plan.relationsToAdd()).isEmpty();
    }

    @Test
    void duplicateAfterRewiringIsMergedIntoTheExistingRelation() {
        TopicRelation existing = rel(a, c, RelationType.RELATED);
        TopicRelation rewired = rel(b, c, RelationType.RELATED);

        var plan = TopicMergePlanner.plan(b, a, Map.of(), List.of(existing, rewired));

        assertThat(plan.relationsToDelete()).containsExactly(rewired.relationId());
        assertThat(plan.relationsToAdd()).isEmpty();
    }

    @Test
    void subtopicThatWouldCloseACycleIsRejected() {
        // c는 a의 하위 주제다. b가 c의 상위 주제가 되면 a-c 사이에 순환이 생기므로 버린다
        TopicRelation existingSubtopic = rel(c, a, RelationType.SUBTOPIC);
        TopicRelation rewired = rel(b, c, RelationType.SUBTOPIC);

        var plan = TopicMergePlanner.plan(b, a, Map.of(), List.of(existingSubtopic, rewired));

        assertThat(plan.relationsToDelete()).containsExactly(rewired.relationId());
        assertThat(plan.relationsToAdd()).isEmpty();
    }

    @Test
    void topicsThatPointedAtTheSourceAreRepointedToTheSurvivor() {
        Map<UUID, UUID> mergedInto = new HashMap<>();
        UUID earlierMerge = UUID.randomUUID();
        mergedInto.put(earlierMerge, b);

        var plan = TopicMergePlanner.plan(b, a, mergedInto, List.of());

        assertThat(plan.repointTopicIds()).containsExactly(earlierMerge);
    }

    @Test
    void targetThatWasAlreadyMergedResolvesToItsFinalSurvivor() {
        Map<UUID, UUID> mergedInto = Map.of(a, c);

        var plan = TopicMergePlanner.plan(b, a, mergedInto, List.of(rel(b, d, RelationType.INFLUENCES)));

        assertThat(plan.survivorId()).isEqualTo(c);
        assertThat(plan.relationsToAdd()).extracting(r -> r.fromTopicId() + ">" + r.toTopicId())
                .containsExactly(c + ">" + d);
    }

    @Test
    void symmetricRelationIsStoredInCanonicalOrder() {
        // RELATED는 대칭이므로 방향이 바뀌어도 같은 관계로 저장된다
        var plan = TopicMergePlanner.plan(b, a, Map.of(), List.of(rel(c, b, RelationType.RELATED)));

        TopicRelation added = plan.relationsToAdd().get(0);
        TopicRelationRules.Edge canonical = TopicRelationRules.canonical(a, c, RelationType.RELATED);
        assertThat(added.fromTopicId()).isEqualTo(canonical.from());
        assertThat(added.toTopicId()).isEqualTo(canonical.to());
    }
}
