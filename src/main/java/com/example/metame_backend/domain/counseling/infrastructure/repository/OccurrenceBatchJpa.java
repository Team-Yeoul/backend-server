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

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OccurrenceBatchJpa extends JpaRepository<OccurrenceBatchEntity, OccurrenceBatchEntity.Id> {

    List<OccurrenceBatchEntity> findByBatchId(UUID batchId);

    List<OccurrenceBatchEntity> findByOccurrenceId(UUID occurrenceId);

    long countByOccurrenceId(UUID occurrenceId);

    void deleteByOccurrenceIdAndBatchId(UUID occurrenceId, UUID batchId);
}
