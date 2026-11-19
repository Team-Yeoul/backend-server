package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatBatch;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatBatchRepositoryPort {
    ChatBatch save(ChatBatch batch);
    Optional<ChatBatch> findById(UUID batchId);

    /** 행 잠금을 잡고 DB의 최신 상태로 다시 읽는다. 같은 트랜잭션에서 먼저 읽은 관리 엔티티를 쓰지 않는다. */
    Optional<ChatBatch> findByIdForUpdate(UUID batchId);
    /** 스트림(브랜치 메인 또는 사이드 스레드)의 열린 배치. 스트림당 최대 하나다. */
    Optional<ChatBatch> findOpenBatch(UUID branchId, UUID sideThreadId);
    long countMessages(UUID batchId);
    void addMessage(UUID batchId, UUID messageId, int sequenceNo);
    List<UUID> findMessageIds(UUID batchId);
    /** 메시지가 이미 어떤 배치에든 들어 있는지 (아웃박스 중복 전달을 무시하려고 쓴다, §85). */
    boolean isMessageAssigned(UUID messageId);
    /** 열려 있고 마지막 활동(updatedAt)이 기준 시각보다 이른 배치. 한 번에 최대 100개, 오래된 순. */
    List<ChatBatch> findIdleOpenBatches(java.time.LocalDateTime lastActivityBefore);
    /** 닫혔고 임베딩이 PENDING인 배치 (한 번에 최대 20개, 오래된 순). */
    List<ChatBatch> findPendingClosed();
    /** 닫혔고 아직 분석하지 않은 배치 (한 번에 최대 20개, 오래된 순). */
    List<ChatBatch> findPendingAnalysis();
    void saveAnalysisVersion(java.util.UUID batchId, String version);
    /** 배치 요약을 저장한다 (§84 구조화 출력의 Summary). */
    void saveBatchSummary(java.util.UUID batchId, String summary);
    /** 닫혔고 분석 버전이 현재 버전과 다른 배치 (분석 버전 재계산 대상, §40). 최대 20개. */
    List<ChatBatch> findStaleAnalysis(String currentVersion);
}
