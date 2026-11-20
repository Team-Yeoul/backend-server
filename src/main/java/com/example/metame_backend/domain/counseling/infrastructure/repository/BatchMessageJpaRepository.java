package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.BatchMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BatchMessageJpaRepository extends JpaRepository<BatchMessageEntity, BatchMessageEntity.Id> {

    long countByBatchId(UUID batchId);

    List<BatchMessageEntity> findByBatchIdOrderBySequenceNoAsc(UUID batchId);

    boolean existsByMessageId(UUID messageId);
}
