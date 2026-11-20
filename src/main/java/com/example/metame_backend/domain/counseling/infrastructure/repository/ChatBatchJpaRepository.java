package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatBatchEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChatBatchJpaRepository extends JpaRepository<ChatBatchEntity, UUID> {

    Optional<ChatBatchEntity> findFirstByBranchIdAndSideThreadIdIsNullAndStatusOrderByCreatedAtDesc(
            UUID branchId, ChatBatchStatus status);

    Optional<ChatBatchEntity> findFirstBySideThreadIdAndStatusOrderByCreatedAtDesc(
            UUID sideThreadId, ChatBatchStatus status);

    List<ChatBatchEntity> findTop20ByStatusAndAnalysisVersionIsNullOrderByUpdatedAtAsc(ChatBatchStatus status);

    List<ChatBatchEntity> findTop20ByStatusAndAnalysisVersionIsNotNullAndAnalysisVersionNotOrderByUpdatedAtAsc(
            ChatBatchStatus status, String analysisVersion);

    List<ChatBatchEntity> findTop100ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            ChatBatchStatus status, LocalDateTime updatedAt);

    List<ChatBatchEntity> findTop20ByStatusAndEmbeddingStateOrderByUpdatedAtAsc(
            ChatBatchStatus status, BatchEmbeddingState embeddingState);
}
