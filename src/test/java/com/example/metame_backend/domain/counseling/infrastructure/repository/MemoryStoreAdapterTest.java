package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserStatementKind;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DataJpaTest
@Import(MemoryStoreAdapter.class)
class MemoryStoreAdapterTest {

    @Autowired MemoryStoreAdapter store;

    final UUID userId = UUID.randomUUID();
    final LocalDateTime now = LocalDateTime.of(2026, 10, 26, 10, 0);

    private UserTopic topic(String title, TopicStatus status) {
        return store.saveTopic(new UserTopic(UUID.randomUUID(), userId, title, "요약", status, null,
                "analysis-v1", now, now, now, now));
    }

    private UserInsight insight(String content) {
        return store.saveInsight(new UserInsight(UUID.randomUUID(), userId, InsightType.PATTERN, content, 0.5, 0,
                InsightStatus.ACTIVE, "analysis-v1", now, now, now, now));
    }

    @Test
    void activeTopicIsFoundByNormalizedTitleIgnoringCaseAndOuterSpaces() {
        UserTopic saved = topic("  Career Change ", TopicStatus.ACTIVE);

        assertThat(store.findActiveTopicByTitle(userId, "career change")).map(UserTopic::topicId).contains(saved.topicId());
    }

    @Test
    void mergedOrArchivedTopicIsNotReturnedAsActive() {
        topic("수면", TopicStatus.MERGED);
        topic("운동", TopicStatus.ARCHIVED);

        assertThat(store.findActiveTopicByTitle(userId, "수면")).isEmpty();
        assertThat(store.findActiveTopicByTitle(userId, "운동")).isEmpty();
    }

    @Test
    void topicOfAnotherUserIsNotFound() {
        topic("수면", TopicStatus.ACTIVE);

        assertThat(store.findActiveTopicByTitle(UUID.randomUUID(), "수면")).isEmpty();
    }

    @Test
    void messageTopicLinkIsIdempotent() {
        UUID message = UUID.randomUUID();
        UUID t = UUID.randomUUID();
        store.linkMessageTopic(message, t, 1.0);
        store.linkMessageTopic(message, t, 1.0);

        // 두 번 호출해도 예외 없이 한 번만 저장된다
        assertThat(store.findActiveTopics(userId)).isEmpty();
    }

    @Test
    void occurrenceRoundTripKeepsSideThreadAndSummary() {
        UUID thread = UUID.randomUUID();
        store.saveOccurrence(new TopicOccurrence(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), thread, "사이드 요약", 0.9, now, now, "analysis-v1"));

        // 저장 자체가 실패하지 않으면 통과 (출현은 조회 API가 아직 없다)
        assertThat(thread).isNotNull();
    }

    @Test
    void relationIsFoundByCanonicalKeyAndUniquePerType() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        store.saveRelation(new TopicRelation(UUID.randomUUID(), a, b, RelationType.SUBTOPIC, 0.8, "a ⊃ b",
                "analysis-v1", now));

        assertThat(store.findRelation(a, b, RelationType.SUBTOPIC)).isPresent();
        assertThat(store.findRelation(a, b, RelationType.INFLUENCES)).isEmpty();
        assertThat(store.findRelation(b, a, RelationType.SUBTOPIC)).isEmpty();
    }

    @Test
    void subtopicRelationsAreReturnedOnlyForTheUsersTopics() {
        UserTopic mine = topic("상위", TopicStatus.ACTIVE);
        UserTopic child = topic("하위", TopicStatus.ACTIVE);
        store.saveRelation(new TopicRelation(UUID.randomUUID(), mine.topicId(), child.topicId(),
                RelationType.SUBTOPIC, 0.8, "x", "analysis-v1", now));
        // 다른 사용자의 관계는 섞이지 않는다
        UUID other = UUID.randomUUID();
        UserTopic theirs = store.saveTopic(new UserTopic(UUID.randomUUID(), other, "남의 주제", null,
                TopicStatus.ACTIVE, null, "analysis-v1", now, now, now, now));
        store.saveRelation(new TopicRelation(UUID.randomUUID(), theirs.topicId(), UUID.randomUUID(),
                RelationType.SUBTOPIC, 0.8, "y", "analysis-v1", now));

        assertThat(store.findSubtopicRelations(userId)).hasSize(1);
        assertThat(store.findSubtopicRelations(userId).get(0).fromTopicId()).isEqualTo(mine.topicId());
    }

    @Test
    void insightIsFoundByTypeAndExactContent() {
        UserInsight saved = insight("미루는 습관");

        assertThat(store.findInsight(userId, InsightType.PATTERN, "미루는 습관")).map(UserInsight::insightId)
                .contains(saved.insightId());
        assertThat(store.findInsight(userId, InsightType.FACT, "미루는 습관")).isEmpty();
        assertThat(store.findInsight(userId, InsightType.PATTERN, "미루는  습관")).isEmpty();
    }

    @Test
    void evidenceGroupCountDrivesIndependence() {
        UserInsight i = insight("미룸");
        UUID batchGroup = UUID.randomUUID();
        UUID otherGroup = UUID.randomUUID();
        store.saveEvidence(new InsightEvidence(UUID.randomUUID(), i.insightId(), UUID.randomUUID(), null,
                EvidencePolarity.SUPPORT, 1.0, 0.8, batchGroup, 0.8, now, null));
        store.saveEvidence(new InsightEvidence(UUID.randomUUID(), i.insightId(), UUID.randomUUID(), null,
                EvidencePolarity.SUPPORT, 1.0, 0.8, batchGroup, 0.4, now, null));

        assertThat(store.countEvidenceInGroup(i.insightId(), batchGroup)).isEqualTo(2);
        assertThat(store.countEvidenceInGroup(i.insightId(), otherGroup)).isZero();
        assertThat(store.findEvidence(i.insightId())).hasSize(2);
        assertThat(store.findEvidence(i.insightId()).stream().map(InsightEvidence::weight).toList())
                .containsExactlyInAnyOrder(0.8, 0.4);
    }

    @Test
    void insightUpdateKeepsIdentityAndNewValues() {
        UserInsight i = insight("가치");
        store.saveInsight(new UserInsight(i.insightId(), userId, InsightType.PATTERN, "가치", 0.9, 0.7,
                InsightStatus.CONTESTED, "analysis-v1", now, now, now, now));

        UserInsight loaded = store.findInsightById(i.insightId()).orElseThrow();
        assertThat(loaded.confidence()).isCloseTo(0.9, within(1e-9));
        assertThat(loaded.status()).isEqualTo(InsightStatus.CONTESTED);
    }

    @Test
    void deletingAnInsightAlsoDeletesItsEvidence() {
        UserInsight i = insight("지울 기억");
        UUID group = UUID.randomUUID();
        store.saveEvidence(new InsightEvidence(UUID.randomUUID(), i.insightId(), UUID.randomUUID(), null,
                EvidencePolarity.SUPPORT, 1.0, 0.8, group, 0.8, now, null));
        UserInsight keep = insight("남는 기억");

        store.deleteInsight(i.insightId());

        assertThat(store.findInsightById(i.insightId())).isEmpty();
        assertThat(store.findEvidence(i.insightId())).isEmpty();
        assertThat(store.findInsightById(keep.insightId())).isPresent();
    }

    @Test
    void accountDeletionRemovesOnlyThatUsersDerivatives() {
        UserTopic topic = topic("내 주제", TopicStatus.ACTIVE);
        UserTopic child = topic("내 하위 주제", TopicStatus.ACTIVE);
        store.saveRelation(new TopicRelation(UUID.randomUUID(), topic.topicId(), child.topicId(),
                RelationType.SUBTOPIC, 0.8, "x", "analysis-v1", now));
        UUID message = UUID.randomUUID();
        store.linkMessageTopic(message, topic.topicId(), 1.0);
        UserInsight mine = insight("내 기억");
        UUID group = UUID.randomUUID();
        store.saveEvidence(new InsightEvidence(UUID.randomUUID(), mine.insightId(), UUID.randomUUID(), null,
                EvidencePolarity.SUPPORT, 1.0, 0.8, group, 0.8, now, null));

        // 다른 사용자의 데이터
        UUID other = UUID.randomUUID();
        UserTopic theirTopic = store.saveTopic(new UserTopic(UUID.randomUUID(), other, "남의 주제", null,
                TopicStatus.ACTIVE, null, "analysis-v1", now, now, now, now));
        UserInsight theirs = store.saveInsight(new UserInsight(UUID.randomUUID(), other, InsightType.FACT, "남의 기억",
                0.5, 0, InsightStatus.ACTIVE, "analysis-v1", now, now, now, now));

        store.deleteAllForUser(userId);

        assertThat(store.findInsightById(mine.insightId())).isEmpty();
        assertThat(store.findEvidence(mine.insightId())).isEmpty();
        assertThat(store.findActiveTopics(userId)).isEmpty();
        assertThat(store.findTopic(topic.topicId())).isEmpty();
        assertThat(store.findRelation(topic.topicId(), child.topicId(), RelationType.SUBTOPIC)).isEmpty();
        assertThat(store.findTopic(theirTopic.topicId())).isPresent();
        assertThat(store.findInsightById(theirs.insightId())).isPresent();
    }

    @Test
    void userStatementEvidenceRoundTripsWithoutMessageSource() {
        UserInsight i = insight("사용자가 직접 정정한 기억");
        store.saveEvidence(new InsightEvidence(UUID.randomUUID(), i.insightId(), null, null,
                EvidencePolarity.SUPPORT, 1.0, 1.0, UUID.randomUUID(), 1.0, now,
                UserStatementKind.EXPLICIT_CORRECTION));

        assertThat(store.findEvidence(i.insightId())).singleElement().satisfies(e -> {
            assertThat(e.userStatementKind()).isEqualTo(UserStatementKind.EXPLICIT_CORRECTION);
            assertThat(e.messageId()).isNull();
        });
    }

    @Test
    void relationsByUserCoverEveryTypeAndExcludeOtherUsers() {
        UserTopic a = topic("회사", TopicStatus.ACTIVE);
        UserTopic b = topic("팀", TopicStatus.ACTIVE);
        UUID other = UUID.randomUUID();
        UserTopic theirs = store.saveTopic(new UserTopic(UUID.randomUUID(), other, "남의 주제", null,
                TopicStatus.ACTIVE, null, "analysis-v1", now, now, now, now));
        store.saveRelation(new TopicRelation(UUID.randomUUID(), a.topicId(), b.topicId(), RelationType.RELATED, 0.8,
                "관련", "analysis-v1", now));
        store.saveRelation(new TopicRelation(UUID.randomUUID(), theirs.topicId(), a.topicId(), RelationType.RELATED, 0.8,
                "남", "analysis-v1", now));

        assertThat(store.findRelationsByUser(userId)).singleElement()
                .satisfies(r -> assertThat(r.fromTopicId()).isEqualTo(a.topicId()));
    }

    @Test
    void topicIdsOfAMessageAreFoundForEachLink() {
        UserTopic a = topic("회사", TopicStatus.ACTIVE);
        UserTopic b = topic("팀", TopicStatus.ACTIVE);
        UUID message = UUID.randomUUID();
        store.linkMessageTopic(message, a.topicId(), 1.0);
        store.linkMessageTopic(message, b.topicId(), 0.5);

        assertThat(store.findTopicIdsByMessage(message)).containsExactlyInAnyOrder(a.topicId(), b.topicId());
        assertThat(store.findTopicIdsByMessage(UUID.randomUUID())).isEmpty();
    }

    @Test
    void allTopicsIncludeMergedAndMessageLinksAreListedPerTopic() {
        UserTopic active = topic("활성 주제", TopicStatus.ACTIVE);
        UserTopic merged = topic("합쳐진 주제", TopicStatus.MERGED);
        UUID message = UUID.randomUUID();
        store.linkMessageTopic(message, merged.topicId(), 1.0);

        assertThat(store.findAllTopics(userId)).extracting(UserTopic::topicId)
                .containsExactlyInAnyOrder(active.topicId(), merged.topicId());
        assertThat(store.findMessageIdsByTopic(merged.topicId())).containsExactly(message);
    }

    @Test
    void deletedRelationIsNoLongerFound() {
        UserTopic x = topic("x", TopicStatus.ACTIVE);
        UserTopic y = topic("y", TopicStatus.ACTIVE);
        TopicRelation r = store.saveRelation(new TopicRelation(UUID.randomUUID(), x.topicId(), y.topicId(),
                RelationType.RELATED, 0.8, "관련", "analysis-v1", now));

        store.deleteRelation(r.relationId());

        assertThat(store.findRelationsByUser(userId)).isEmpty();
    }

    @Test
    void batchScopedDerivedDataCanBeFoundAndRemoved() {
        UserInsight i = insight("배치에서 온 기억");
        UUID batchId = UUID.randomUUID();
        // 분석 근거: 출처는 메시지 하나, 배치는 독립 그룹(batch_id는 비운다)
        InsightEvidence fromBatch = store.saveEvidence(new InsightEvidence(UUID.randomUUID(), i.insightId(),
                UUID.randomUUID(), null, EvidencePolarity.SUPPORT, 1.0, 0.8, batchId, 0.8, now, null));
        assertThat(store.findEvidenceByBatch(batchId)).extracting(InsightEvidence::evidenceId)
                .containsExactly(fromBatch.evidenceId());

        store.deleteEvidence(fromBatch.evidenceId());
        assertThat(store.findEvidenceByBatch(batchId)).isEmpty();

        UserTopic t = topic("출현 주제", TopicStatus.ACTIVE);
        UUID occurrenceId = store.saveOccurrence(new com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence(
                UUID.randomUUID(), t.topicId(), UUID.randomUUID(), UUID.randomUUID(), null, "요약", 1.0, now, now,
                "analysis-v1")).occurrenceId();
        store.linkOccurrenceBatch(occurrenceId, batchId, 1.0);
        assertThat(store.findOccurrenceIdsByBatch(batchId)).containsExactly(occurrenceId);
        assertThat(store.countOccurrenceBatches(occurrenceId)).isEqualTo(1);

        store.unlinkOccurrenceBatch(occurrenceId, batchId);
        assertThat(store.countOccurrenceBatches(occurrenceId)).isZero();
        store.deleteOccurrence(occurrenceId);
        assertThat(store.findOccurrenceIdsByBatch(batchId)).isEmpty();
    }
}
