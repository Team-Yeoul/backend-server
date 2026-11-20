package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicOccurrence;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicRelation;
import com.example.metame_backend.domain.counseling.domain.analysis.UserInsight;
import com.example.metame_backend.domain.counseling.domain.analysis.UserTopic;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 장기 기억(주제, 출현, 관계, 인사이트, 근거) 저장 포트. */
public interface MemoryStorePort {

    UserTopic saveTopic(UserTopic topic);
    Optional<UserTopic> findTopic(UUID topicId);
    /** 정규화된 제목이 같은 활성 주제. 같은 주제 판단(SAME)의 가장 단순한 형태다. */
    Optional<UserTopic> findActiveTopicByTitle(UUID userId, String normalizedTitle);
    List<UserTopic> findActiveTopics(UUID userId);
    /** 사용자의 모든 주제 (MERGED 포함). 병합 체인을 따라가거나 병합 계획을 세울 때 쓴다. */
    List<UserTopic> findAllTopics(UUID userId);
    /** 주제에 연결된 메시지 id들. */
    List<UUID> findMessageIdsByTopic(UUID topicId);
    void deleteRelation(UUID relationId);
    /** 기억의 근거 배치가 속한 사이드 스레드들 (문맥 친화도, §63). */
    Set<UUID> findSideThreadIdsOfInsight(UUID insightId);
    /** 출현이 속한 배치 id들 (주제 분리 때 메시지를 옮기려고 쓴다, §37). */
    List<UUID> findBatchIdsByOccurrence(UUID occurrenceId);
    /** 주제의 출현들 (요약 재구성용, §39). */
    List<TopicOccurrence> findOccurrencesByTopic(UUID topicId);
    /** 배치가 만든 근거 (재계산용, §40). 분석 근거의 독립 그룹이 배치 ID다 (§29). */
    List<InsightEvidence> findEvidenceByBatch(UUID batchId);
    void deleteEvidence(UUID evidenceId);
    /** 배치가 연결된 출현 id들 (재계산용, §40). */
    List<UUID> findOccurrenceIdsByBatch(UUID batchId);
    void unlinkOccurrenceBatch(UUID occurrenceId, UUID batchId);
    long countOccurrenceBatches(UUID occurrenceId);
    void deleteOccurrence(UUID occurrenceId);
    void deleteMessageTopicLinks(UUID messageId);
    void linkMessageTopic(UUID messageId, UUID topicId, double relevance);

    TopicOccurrence saveOccurrence(TopicOccurrence occurrence);
    void linkOccurrenceBatch(UUID occurrenceId, UUID batchId, double relevance);

    /** 같은 (from, to, type) 관계가 이미 있으면 그것을 반환한다. */
    Optional<TopicRelation> findRelation(UUID fromTopicId, UUID toTopicId, com.example.metame_backend.domain.counseling.domain.analysis.RelationType type);
    List<TopicRelation> findSubtopicRelations(UUID userId);
    /** 사용자의 모든 종류 관계 (그래프 탐색용). */
    List<TopicRelation> findRelationsByUser(UUID userId);
    /** 메시지가 속한 주제 id들. */
    List<UUID> findTopicIdsByMessage(UUID messageId);
    TopicRelation saveRelation(TopicRelation relation);

    UserInsight saveInsight(UserInsight insight);
    Optional<UserInsight> findInsight(UUID userId, InsightType type, String content);
    Optional<UserInsight> findInsightById(UUID insightId);
    InsightEvidence saveEvidence(InsightEvidence evidence);
    List<InsightEvidence> findEvidence(UUID insightId);
    long countEvidenceInGroup(UUID insightId, UUID groupId);

    /** 사용자의 모든 인사이트 (상태 무관). */
    List<UserInsight> findInsightsByUser(UUID userId);
    /** 인사이트와 그 근거를 함께 지운다 (§86). */
    void deleteInsight(UUID insightId);
    /** 사용자의 기억 파생 데이터 전부를 지운다 (계정 탈퇴, §86). */
    void deleteAllForUser(UUID userId);
}
