package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 닫힌 배치 중 아직 분석하지 않은 것을 주기적으로 분석한다.
 * 분석 실패한 배치는 분석 버전이 비어 있으므로 다음 주기에 다시 시도한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.memory.analysis.enabled", havingValue = "true")
public class BatchAnalysisWorker {

    private final ChatBatchRepositoryPort batches;
    private final MemoryAnalysisService analysis;
    private final BatchRebuildService rebuild;

    @Scheduled(fixedDelayString = "${ai.memory.analysis.delay-ms:120000}")
    public void analyzePendingBatches() {
        for (ChatBatch batch : batches.findPendingAnalysis()) {
            try {
                analysis.analyzeBatch(batch.getBatchId());
            } catch (RuntimeException e) {
                // 한 배치의 실패가 나머지를 막지 않게 한다
                log.warn("Batch analysis failed, will retry: batchId={}, reason={}", batch.getBatchId(), e.getMessage());
            }
        }
        // 분석 버전이 바뀐 배치는 다시 분석한다 (§40)
        for (ChatBatch batch : batches.findStaleAnalysis(MemoryAnalysisService.ANALYSIS_VERSION)) {
            try {
                rebuild.rebuild(batch.getBatchId());
            } catch (RuntimeException e) {
                log.warn("Batch rebuild failed, will retry: batchId={}, reason={}", batch.getBatchId(), e.getMessage());
            }
        }
    }
}
