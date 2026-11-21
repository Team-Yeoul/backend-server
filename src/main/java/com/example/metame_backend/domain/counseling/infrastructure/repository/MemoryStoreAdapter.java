package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;
import com.example.metame_backend.domain.counseling.infrastructure.entity.InsightEvidenceEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageTopicEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.OccurrenceBatchEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.TopicOccurrenceEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.TopicRelationEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.UserInsightEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.UserTopicEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MemoryStoreAdapter implements MemoryStorePort {

    private final UserTopicJpa topics;
    private final MessageTopicJpa messageTopics;
    private final TopicOccurrenceJpa occurrences;
    private final OccurrenceBatchJpa occurrenceBatches;
    private final TopicRelationJpa relations;
    private final UserInsightJpa insights;
    private final InsightEvidenceJpa evidences;
    private final BranchRelationJpa branchRelations;

    @Override
    public UserTopic saveTopic(UserTopic topic) {
        return toDomain(topics.save(UserTopicEntity.builder()
                .topicId(topic.topicId()).userId(topic.userId()).title(topic.title()).summary(topic.summary())
                .status(topic.status()).mergedIntoTopicId(topic.mergedIntoTopicId())
                .analysisVersion(topic.analysisVersion()).firstObservedAt(topic.firstObservedAt())
                .lastObservedAt(topic.lastObservedAt()).createdAt(topic.createdAt()).updatedAt(topic.updatedAt())
                .build()));
    }

    @Override
    public Optional<UserTopic> findTopic(UUID topicId) {
        return topics.findById(topicId).map(MemoryStoreAdapter::toDomain);
    }

    @Override
    public Optional<UserTopic> findActiveTopicByTitle(UUID userId, String normalizedTitle) {
        return topics.findActiveByTitleKey(userId, TopicStatus.ACTIVE, normalizedTitle).stream()
                .findFirst().map(MemoryStoreAdapter::toDomain);
    }

    @Override
    public List<UserTopic> findAllTopics(UUID userId) {
        return topics.findByUserId(userId).stream().map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    public List<UUID> findMessageIdsByTopic(UUID topicId) {
        return messageTopics.findByTopicId(topicId).stream().map(MessageTopicEntity::getMessageId).toList();
    }

    @Override
    public Set<UUID> findSideThreadIdsOfInsight(UUID insightId) {
        return new java.util.HashSet<>(evidences.findSideThreadIdsOfInsight(insightId));
    }

    @Override
    public List<UUID> findBatchIdsByOccurrence(UUID occurrenceId) {
        return occurrenceBatches.findByOccurrenceId(occurrenceId).stream().map(OccurrenceBatchEntity::getBatchId).toList();
    }

    @Override
    public List<TopicOccurrence> findOccurrencesByTopic(UUID topicId) {
        return occurrences.findByTopicId(topicId).stream().map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    public void deleteRelation(UUID relationId) {
        relations.deleteById(relationId);
    }

    @Override
    public List<InsightEvidence> findEvidenceByBatch(UUID batchId) {
        // 배치가 만든 근거는 독립 그룹(배치 ID)으로 찾는다. batch_id 컬럼은 쓰지 않는다.
        return evidences.findByIndependenceGroupId(batchId).stream().map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    public void deleteEvidence(UUID evidenceId) {
        evidences.deleteById(evidenceId);
    }

    @Override
    public List<UUID> findOccurrenceIdsByBatch(UUID batchId) {
        return occurrenceBatches.findByBatchId(batchId).stream().map(OccurrenceBatchEntity::getOccurrenceId).toList();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void unlinkOccurrenceBatch(UUID occurrenceId, UUID batchId) {
        occurrenceBatches.deleteByOccurrenceIdAndBatchId(occurrenceId, batchId);
    }

    @Override
    public long countOccurrenceBatches(UUID occurrenceId) {
        return occurrenceBatches.countByOccurrenceId(occurrenceId);
    }

    @Override
    public void deleteOccurrence(UUID occurrenceId) {
        occurrences.deleteById(occurrenceId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void deleteMessageTopicLinks(UUID messageId) {
        messageTopics.deleteByMessageId(messageId);
    }

    @Override
    public List<UserTopic> findActiveTopics(UUID userId) {
        return topics.findByUserIdAndStatus(userId, TopicStatus.ACTIVE).stream()
                .map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    public void linkMessageTopic(UUID messageId, UUID topicId, double relevance) {
        if (!messageTopics.existsById(new MessageTopicEntity.Id(messageId, topicId))) {
            messageTopics.save(new MessageTopicEntity(messageId, topicId, ScoreValues.toBigDecimal(relevance)));
        }
    }

    @Override
    public TopicOccurrence saveOccurrence(TopicOccurrence occurrence) {
        LocalDateTime now = LocalDateTime.now();
        occurrences.save(TopicOccurrenceEntity.builder()
                .occurrenceId(occurrence.occurrenceId()).topicId(occurrence.topicId())
                .sessionId(occurrence.sessionId()).branchId(occurrence.branchId())
                .sideThreadId(occurrence.sideThreadId()).localSummary(occurrence.localSummary())
                .confidence(ScoreValues.toBigDecimal(occurrence.confidence())).firstObservedAt(occurrence.firstObservedAt())
                .lastObservedAt(occurrence.lastObservedAt()).analysisVersion(occurrence.analysisVersion())
                .createdAt(now).updatedAt(now).build());
        return occurrence;
    }

    @Override
    public void linkOccurrenceBatch(UUID occurrenceId, UUID batchId, double relevance) {
        occurrenceBatches.save(new OccurrenceBatchEntity(occurrenceId, batchId, ScoreValues.toBigDecimal(relevance)));
    }

    @Override
    public Optional<TopicRelation> findRelation(UUID fromTopicId, UUID toTopicId, RelationType type) {
        return relations.findByFromTopicIdAndToTopicIdAndRelationType(fromTopicId, toTopicId, type)
                .map(MemoryStoreAdapter::toDomain);
    }

    @Override
    public List<TopicRelation> findSubtopicRelations(UUID userId) {
        return relations.findByTypeForUser(RelationType.SUBTOPIC, userId).stream()
                .map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    public List<TopicRelation> findRelationsByUser(UUID userId) {
        return relations.findAllForUser(userId).stream().map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    public List<UUID> findTopicIdsByMessage(UUID messageId) {
        return messageTopics.findByMessageId(messageId).stream().map(MessageTopicEntity::getTopicId).toList();
    }

    @Override
    public TopicRelation saveRelation(TopicRelation relation) {
        LocalDateTime now = LocalDateTime.now();
        relations.save(TopicRelationEntity.builder()
                .relationId(relation.relationId()).fromTopicId(relation.fromTopicId())
                .toTopicId(relation.toTopicId()).relationType(relation.relationType())
                .confidence(ScoreValues.toBigDecimal(relation.confidence())).relationSummary(relation.relationSummary())
                .analysisVersion(relation.analysisVersion()).createdAt(now).updatedAt(now).build());
        return relation;
    }

    @Override
    public UserInsight saveInsight(UserInsight insight) {
        insights.save(UserInsightEntity.builder()
                .insightId(insight.insightId()).userId(insight.userId()).insightType(insight.insightType())
                .content(insight.content()).confidence(ScoreValues.toBigDecimal(insight.confidence())).stability(ScoreValues.toBigDecimal(insight.stability()))
                .status(insight.status()).analysisVersion(insight.analysisVersion())
                .firstObservedAt(insight.firstObservedAt()).lastReinforcedAt(insight.lastReinforcedAt())
                .createdAt(insight.createdAt()).updatedAt(insight.updatedAt()).build());
        return insight;
    }

    @Override
    public Optional<UserInsight> findInsight(UUID userId, InsightType type, String content) {
        return insights.findFirstByUserIdAndInsightTypeAndContent(userId, type, content).map(MemoryStoreAdapter::toDomain);
    }

    @Override
    public Optional<UserInsight> findInsightById(UUID insightId) {
        return insights.findById(insightId).map(MemoryStoreAdapter::toDomain);
    }

    @Override
    public InsightEvidence saveEvidence(InsightEvidence evidence) {
        evidences.save(InsightEvidenceEntity.builder()
                .evidenceId(evidence.evidenceId()).insightId(evidence.insightId()).messageId(evidence.messageId())
                .batchId(evidence.batchId()).polarity(evidence.polarity())
                .sourceReliability(ScoreValues.toBigDecimal(evidence.sourceReliability())).explicitness(ScoreValues.toBigDecimal(evidence.explicitness()))
                .independenceGroupId(evidence.independenceGroupId()).weight(ScoreValues.toBigDecimal(evidence.weight()))
                .createdAt(evidence.createdAt()).userStatementKind(evidence.userStatementKind()).build());
        return evidence;
    }

    @Override
    public List<InsightEvidence> findEvidence(UUID insightId) {
        return evidences.findByInsightId(insightId).stream().map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    public long countEvidenceInGroup(UUID insightId, UUID groupId) {
        return evidences.countByInsightIdAndIndependenceGroupId(insightId, groupId);
    }

    @Override
    public List<UserInsight> findInsightsByUser(UUID userId) {
        return insights.findByUserId(userId).stream().map(MemoryStoreAdapter::toDomain).toList();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void deleteInsight(UUID insightId) {
        evidences.deleteByInsightId(insightId);
        insights.deleteById(insightId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void deleteAllForUser(UUID userId) {
        branchRelations.deleteForUser(userId);
        List<UUID> insightIds = insights.findByUserId(userId).stream().map(UserInsightEntity::getInsightId).toList();
        for (UUID insightId : insightIds) {
            evidences.deleteByInsightId(insightId);
        }
        insights.deleteAll(insights.findByUserId(userId));
        List<UUID> topicIds = topics.findByUserIdAndStatus(userId, TopicStatus.ACTIVE).stream()
                .map(UserTopicEntity::getTopicId).toList();
        List<UUID> allTopicIds = new java.util.ArrayList<>(topicIds);
        allTopicIds.addAll(topics.findByUserIdAndStatus(userId, TopicStatus.MERGED).stream()
                .map(UserTopicEntity::getTopicId).toList());
        allTopicIds.addAll(topics.findByUserIdAndStatus(userId, TopicStatus.ARCHIVED).stream()
                .map(UserTopicEntity::getTopicId).toList());
        if (!allTopicIds.isEmpty()) {
            relations.deleteByFromTopicIdIn(allTopicIds);
            relations.deleteByToTopicIdIn(allTopicIds);
            messageTopics.deleteByTopicIdIn(allTopicIds);
            occurrences.deleteByTopicIdIn(allTopicIds);
        }
        topics.deleteAll(topics.findAllById(allTopicIds));
    }

    static UserTopic toDomain(UserTopicEntity e) {
        return new UserTopic(e.getTopicId(), e.getUserId(), e.getTitle(), e.getSummary(), e.getStatus(),
                e.getMergedIntoTopicId(), e.getAnalysisVersion(), e.getFirstObservedAt(), e.getLastObservedAt(),
                e.getCreatedAt(), e.getUpdatedAt());
    }

    static TopicRelation toDomain(TopicRelationEntity e) {
        return new TopicRelation(e.getRelationId(), e.getFromTopicId(), e.getToTopicId(), e.getRelationType(),
                ScoreValues.toDouble(e.getConfidence()), e.getRelationSummary(), e.getAnalysisVersion(), e.getCreatedAt());
    }

    static UserInsight toDomain(UserInsightEntity e) {
        return new UserInsight(e.getInsightId(), e.getUserId(), e.getInsightType(), e.getContent(),
                ScoreValues.toDouble(e.getConfidence()), ScoreValues.toDouble(e.getStability()), e.getStatus(), e.getAnalysisVersion(),
                e.getFirstObservedAt(), e.getLastReinforcedAt(), e.getCreatedAt(), e.getUpdatedAt());
    }

    static TopicOccurrence toDomain(TopicOccurrenceEntity e) {
        return new TopicOccurrence(e.getOccurrenceId(), e.getTopicId(), e.getSessionId(), e.getBranchId(),
                e.getSideThreadId(), e.getLocalSummary(), ScoreValues.toDouble(e.getConfidence()),
                e.getFirstObservedAt(), e.getLastObservedAt(), e.getAnalysisVersion());
    }

    static InsightEvidence toDomain(InsightEvidenceEntity e) {
        return new InsightEvidence(e.getEvidenceId(), e.getInsightId(), e.getMessageId(), e.getBatchId(),
                e.getPolarity(), ScoreValues.toDouble(e.getSourceReliability()), ScoreValues.toDouble(e.getExplicitness()), e.getIndependenceGroupId(),
                ScoreValues.toDouble(e.getWeight()), e.getCreatedAt(), e.getUserStatementKind());
    }
}
