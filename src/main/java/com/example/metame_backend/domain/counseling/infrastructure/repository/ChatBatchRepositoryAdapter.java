package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.infrastructure.entity.BatchMessageEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatBatchEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ChatBatchRepositoryAdapter implements ChatBatchRepositoryPort {

    private final ChatBatchJpaRepository batchJpa;
    private final BatchMessageJpaRepository batchMessageJpa;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public ChatBatch save(ChatBatch batch) {
        return batchJpa.save(ChatBatchEntity.fromDomain(batch)).toDomain();
    }

    @Override
    public Optional<ChatBatch> findById(UUID batchId) {
        return batchJpa.findById(batchId).map(ChatBatchEntity::toDomain);
    }

    @Override
    public Optional<ChatBatch> findByIdForUpdate(UUID batchId) {
        return batchJpa.findById(batchId).map(entity -> {
            // 이미 영속성 컨텍스트에 있는 엔티티도 DB에서 다시 읽고 잠근다
            entityManager.refresh(entity, LockModeType.PESSIMISTIC_WRITE);
            return entity.toDomain();
        });
    }

    @Override
    public Optional<ChatBatch> findOpenBatch(UUID branchId, UUID sideThreadId) {
        Optional<ChatBatchEntity> found = sideThreadId == null
                ? batchJpa.findFirstByBranchIdAndSideThreadIdIsNullAndStatusOrderByCreatedAtDesc(branchId, ChatBatchStatus.OPEN)
                : batchJpa.findFirstBySideThreadIdAndStatusOrderByCreatedAtDesc(sideThreadId, ChatBatchStatus.OPEN);
        return found.map(ChatBatchEntity::toDomain);
    }

    @Override
    public long countMessages(UUID batchId) {
        return batchMessageJpa.countByBatchId(batchId);
    }

    @Override
    public void addMessage(UUID batchId, UUID messageId, int sequenceNo) {
        batchMessageJpa.save(new BatchMessageEntity(batchId, messageId, sequenceNo));
    }

    @Override
    public List<UUID> findMessageIds(UUID batchId) {
        return batchMessageJpa.findByBatchIdOrderBySequenceNoAsc(batchId).stream()
                .map(BatchMessageEntity::getMessageId)
                .toList();
    }

    @Override
    public boolean isMessageAssigned(UUID messageId) {
        return batchMessageJpa.existsByMessageId(messageId);
    }

    @Override
    public List<ChatBatch> findIdleOpenBatches(java.time.LocalDateTime lastActivityBefore) {
        return batchJpa.findTop100ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(ChatBatchStatus.OPEN, lastActivityBefore)
                .stream()
                .map(ChatBatchEntity::toDomain)
                .toList();
    }

    @Override
    public List<ChatBatch> findPendingAnalysis() {
        return batchJpa.findTop20ByStatusAndAnalysisVersionIsNullOrderByUpdatedAtAsc(ChatBatchStatus.CLOSED).stream()
                .map(ChatBatchEntity::toDomain)
                .toList();
    }

    @Override
    public List<ChatBatch> findStaleAnalysis(String currentVersion) {
        return batchJpa.findTop20ByStatusAndAnalysisVersionIsNotNullAndAnalysisVersionNotOrderByUpdatedAtAsc(
                        ChatBatchStatus.CLOSED, currentVersion).stream()
                .map(ChatBatchEntity::toDomain)
                .toList();
    }

    @Override
    public void saveBatchSummary(UUID batchId, String summary) {
        batchJpa.findById(batchId).ifPresent(entity -> batchJpa.save(entity.withSummary(summary)));
    }

    @Override
    public void saveAnalysisVersion(UUID batchId, String version) {
        batchJpa.findById(batchId).ifPresent(entity -> batchJpa.save(entity.withAnalysisVersion(version)));
    }

    @Override
    public List<ChatBatch> findPendingClosed() {
        return batchJpa.findTop20ByStatusAndEmbeddingStateOrderByUpdatedAtAsc(
                        ChatBatchStatus.CLOSED, BatchEmbeddingState.PENDING).stream()
                .map(ChatBatchEntity::toDomain)
                .toList();
    }
}
