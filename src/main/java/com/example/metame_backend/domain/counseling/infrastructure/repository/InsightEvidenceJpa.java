package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicStatus;
import com.example.metame_backend.domain.counseling.infrastructure.entity.InsightEvidenceEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageTopicEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.OccurrenceBatchEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.TopicOccurrenceEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.TopicRelationEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.UserInsightEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.UserTopicEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InsightEvidenceJpa extends JpaRepository<InsightEvidenceEntity, UUID> {

    List<InsightEvidenceEntity> findByInsightId(UUID insightId);

    // 분석 근거의 독립 그룹은 배치 ID다 (§29). batch_id는 쓰지 않는다(출처는 message_id 하나).
    List<InsightEvidenceEntity> findByIndependenceGroupId(UUID batchId);

    @Query("select distinct b.sideThreadId from ChatBatchEntity b, InsightEvidenceEntity e "
            + "where e.independenceGroupId = b.batchId and e.insightId = :insightId and b.sideThreadId is not null")
    List<UUID> findSideThreadIdsOfInsight(@Param("insightId") UUID insightId);

    long countByInsightIdAndIndependenceGroupId(UUID insightId, UUID independenceGroupId);

    void deleteByInsightId(UUID insightId);
}
