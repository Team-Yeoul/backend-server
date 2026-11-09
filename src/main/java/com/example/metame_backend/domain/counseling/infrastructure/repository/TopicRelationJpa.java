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
public interface TopicRelationJpa extends JpaRepository<TopicRelationEntity, UUID> {

    Optional<TopicRelationEntity> findByFromTopicIdAndToTopicIdAndRelationType(UUID fromTopicId, UUID toTopicId,
                                                                               RelationType relationType);

    void deleteByFromTopicIdIn(java.util.Collection<UUID> topicIds);

    void deleteByToTopicIdIn(java.util.Collection<UUID> topicIds);

    @Query("select r from TopicRelationEntity r where r.relationType = :type and r.fromTopicId in "
            + "(select t.topicId from UserTopicEntity t where t.userId = :userId)")
    List<TopicRelationEntity> findByTypeForUser(@Param("type") RelationType type, @Param("userId") UUID userId);

    @Query("select r from TopicRelationEntity r where r.fromTopicId in "
            + "(select t.topicId from UserTopicEntity t where t.userId = :userId)")
    List<TopicRelationEntity> findAllForUser(@Param("userId") UUID userId);
}
