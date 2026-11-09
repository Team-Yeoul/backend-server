package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BatchAnalysisWorkerTest {

    @Mock ChatBatchRepositoryPort batches;
    @Mock MemoryAnalysisService analysis;
    @Mock BatchRebuildService rebuild;

    private ChatBatch batch() {
        LocalDateTime now = LocalDateTime.now();
        return ChatBatch.builder().batchId(UUID.randomUUID()).sessionId(UUID.randomUUID()).branchId(UUID.randomUUID())
                .status(ChatBatchStatus.CLOSED).embeddingState(BatchEmbeddingState.DONE).createdAt(now).updatedAt(now)
                .build();
    }

    @Test
    void analyzesEveryPendingBatch() {
        ChatBatch a = batch();
        ChatBatch b = batch();
        given(batches.findPendingAnalysis()).willReturn(List.of(a, b));

        new BatchAnalysisWorker(batches, analysis, rebuild).analyzePendingBatches();

        verify(analysis).analyzeBatch(a.getBatchId());
        verify(analysis).analyzeBatch(b.getBatchId());
    }

    @Test
    void oneFailingBatchDoesNotStopTheOthers() {
        ChatBatch failing = batch();
        ChatBatch fine = batch();
        given(batches.findPendingAnalysis()).willReturn(List.of(failing, fine));
        willThrow(new RuntimeException("LLM down")).given(analysis).analyzeBatch(failing.getBatchId());

        new BatchAnalysisWorker(batches, analysis, rebuild).analyzePendingBatches();

        verify(analysis).analyzeBatch(fine.getBatchId());
    }

    @Test
    void noPendingBatchesMeansNoWork() {
        given(batches.findPendingAnalysis()).willReturn(List.of());

        new BatchAnalysisWorker(batches, analysis, rebuild).analyzePendingBatches();

        verify(analysis, never()).analyzeBatch(any());
    }

    @org.junit.jupiter.api.Test
    void batchAnalyzedWithAnOlderVersionIsRebuiltWithTheCurrentOne() {
        ChatBatch stale = batch();
        org.mockito.BDDMockito.given(batches.findStaleAnalysis(MemoryAnalysisService.ANALYSIS_VERSION))
                .willReturn(java.util.List.of(stale));

        new BatchAnalysisWorker(batches, analysis, rebuild).analyzePendingBatches();

        org.mockito.Mockito.verify(rebuild).rebuild(stale.getBatchId());
    }
}
