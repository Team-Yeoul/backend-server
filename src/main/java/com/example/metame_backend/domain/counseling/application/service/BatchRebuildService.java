package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.MemoryStorePort;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightEvidence;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 배치 하나의 AI 파생 데이터를 지우고 다시 분석한다 (명세 §40). Raw Message는 그대로 둔다.
 *
 * 지우는 것: 배치의 근거, 근거가 사라진 인사이트, 배치의 출현, 배치 메시지의 주제 연결.
 * 다시 만드는 것: 분석 결과. 파생 데이터 삭제와 분석 버전 초기화는 한 트랜잭션이고, 분석 호출은 트랜잭션 밖이다.
 * 분석이 실패하면 분석 버전이 비어 있으므로 다음 주기에 대기열 워커가 다시 시도한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.memory.analysis.enabled", havingValue = "true")
public class BatchRebuildService {

    private final MemoryStorePort store;
    private final ChatBatchRepositoryPort batches;
    private final MemoryAnalysisService analysis;
    private final TransactionTemplate transactionTemplate;

    public void rebuild(UUID batchId) {
        ChatBatch batch = batches.findById(batchId)
                .orElseThrow(() -> new IllegalArgumentException("배치를 찾을 수 없습니다: " + batchId));
        if (batch.getStatus() != ChatBatchStatus.CLOSED) {
            throw new IllegalStateException("열려 있는 배치는 다시 분석하지 않습니다: " + batchId);
        }
        transactionTemplate.executeWithoutResult(status -> clearDerived(batch));
        analysis.analyzeBatch(batchId);
        log.info("Batch rebuilt: batchId={}", batchId);
    }

    // 배치가 만든 파생 데이터를 지운다. 근거가 사라진 인사이트는 지우고, 남은 근거가 있는 인사이트는 다시 계산한다.
    void clearDerived(ChatBatch batch) {
        UUID batchId = batch.getBatchId();
        batches.saveAnalysisVersion(batchId, null);

        Set<UUID> affectedInsights = new LinkedHashSet<>();
        for (InsightEvidence evidence : store.findEvidenceByBatch(batchId)) {
            affectedInsights.add(evidence.insightId());
            store.deleteEvidence(evidence.evidenceId());
        }
        for (UUID insightId : affectedInsights) {
            if (store.findEvidence(insightId).isEmpty()) {
                store.deleteInsight(insightId);
            } else {
                analysis.recomputeInsight(insightId);
            }
        }

        for (UUID occurrenceId : store.findOccurrenceIdsByBatch(batchId)) {
            store.unlinkOccurrenceBatch(occurrenceId, batchId);
            if (store.countOccurrenceBatches(occurrenceId) == 0) {
                store.deleteOccurrence(occurrenceId);
            }
        }

        for (UUID messageId : batches.findMessageIds(batchId)) {
            store.deleteMessageTopicLinks(messageId);
        }
    }
}
