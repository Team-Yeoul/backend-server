package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.BatchEmbeddingStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.TextEmbeddingPort;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BatchEmbeddingWorkerTest {
    @Mock ChatBatchRepositoryPort batches;
    @Mock ChatMessageRepositoryPort messages;
    @Mock TextEmbeddingPort embedding;
    @Mock BatchEmbeddingStorePort store;
    BatchEmbeddingWorker worker;

    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final LocalDateTime now = LocalDateTime.of(2026, 10, 20, 10, 0);

    @BeforeEach
    void setup() {
        worker = new BatchEmbeddingWorker(batches, messages, embedding, store);
    }

    private UUID addMessage(UUID batchId, int sequenceNo, String content) {
        UUID messageId = UUID.randomUUID();
        UUID revisionId = UUID.randomUUID();
        given(messages.findById(messageId)).willReturn(Optional.of(ChatMessage.builder().messageId(messageId)
                .sessionId(sessionId).branchId(branchId).role(ChatRole.USER).activeRevisionId(revisionId)
                .createdAt(now).build()));
        given(messages.findRevisionById(revisionId)).willReturn(Optional.of(MessageRevision.builder()
                .revisionId(revisionId).messageId(messageId).revisionNo(1).content(content).createdAt(now).build()));
        return messageId;
    }

    private ChatBatch closedBatch(UUID id) {
        return ChatBatch.builder().batchId(id).sessionId(sessionId).branchId(branchId).status(ChatBatchStatus.CLOSED)
                .embeddingState(BatchEmbeddingState.PENDING).createdAt(now).updatedAt(now).build();
    }

    private float[] vector(int dim) {
        float[] v = new float[dim];
        for (int i = 0; i < dim; i++) {
            v[i] = i * 0.001f;
        }
        return v;
    }

    @Test
    void textIsBuiltInSequenceOrderFromActiveContent() {
        UUID batch = UUID.randomUUID();
        UUID first = addMessage(batch, 1, "첫 번째");
        UUID second = addMessage(batch, 2, "두 번째");
        given(batches.findMessageIds(batch)).willReturn(List.of(first, second));

        assertThat(worker.buildText(batch)).isEqualTo("첫 번째\n두 번째");
    }

    @Test
    void missingOrBlankMessagesAreSkippedNotFatal() {
        UUID batch = UUID.randomUUID();
        UUID ok = addMessage(batch, 1, "내용");
        UUID blank = addMessage(batch, 2, "   ");
        UUID missing = UUID.randomUUID();
        given(messages.findById(missing)).willReturn(Optional.empty());
        given(batches.findMessageIds(batch)).willReturn(List.of(ok, blank, missing));

        assertThat(worker.buildText(batch)).isEqualTo("내용");
    }

    @Test
    void textLengthBoundary_exactlyMaxIsKeptAndOneOverIsTruncated() {
        UUID batch = UUID.randomUUID();
        UUID exact = addMessage(batch, 1, "가".repeat(BatchEmbeddingWorker.MAX_TEXT_CHARS));
        given(batches.findMessageIds(batch)).willReturn(List.of(exact));
        assertThat(worker.buildText(batch)).hasSize(BatchEmbeddingWorker.MAX_TEXT_CHARS);

        UUID over = addMessage(batch, 2, "나".repeat(BatchEmbeddingWorker.MAX_TEXT_CHARS + 1));
        given(batches.findMessageIds(batch)).willReturn(List.of(over));
        assertThat(worker.buildText(batch)).hasSize(BatchEmbeddingWorker.MAX_TEXT_CHARS);
    }

    @Test
    void successfulEmbeddingIsStoredWithVector() {
        UUID batch = UUID.randomUUID();
        UUID m = addMessage(batch, 1, "상담 내용");
        given(batches.findMessageIds(batch)).willReturn(List.of(m));
        float[] v = vector(1024);
        given(embedding.dimension()).willReturn(1024);
        given(embedding.embed("상담 내용")).willReturn(v);

        worker.embedOne(closedBatch(batch));

        verify(store).save(batch, v);
        verify(store, never()).markDoneWithoutEmbedding(any());
    }

    @Test
    void dimensionMismatchIsRejectedAndNothingIsStored() {
        UUID batch = UUID.randomUUID();
        UUID m = addMessage(batch, 1, "상담 내용");
        given(batches.findMessageIds(batch)).willReturn(List.of(m));
        given(embedding.dimension()).willReturn(1024);
        given(embedding.embed(anyString())).willReturn(vector(768));

        assertThatThrownBy(() -> worker.embedOne(closedBatch(batch))).isInstanceOf(IllegalStateException.class);
        verify(store, never()).save(any(), any());
    }

    @Test
    void emptyBatchIsMarkedDoneWithoutCallingTheModel() {
        UUID batch = UUID.randomUUID();
        given(batches.findMessageIds(batch)).willReturn(List.of());

        worker.embedOne(closedBatch(batch));

        verify(store).markDoneWithoutEmbedding(batch);
        verify(embedding, never()).embed(anyString());
    }

    @Test
    void oneFailingBatchDoesNotStopTheRest() {
        UUID bad = UUID.randomUUID();
        UUID good = UUID.randomUUID();
        UUID badMessage = addMessage(bad, 1, "실패할 내용");
        UUID goodMessage = addMessage(good, 1, "성공할 내용");
        given(batches.findMessageIds(bad)).willReturn(List.of(badMessage));
        given(batches.findMessageIds(good)).willReturn(List.of(goodMessage));
        given(batches.findPendingClosed()).willReturn(List.of(closedBatch(bad), closedBatch(good)));
        given(embedding.dimension()).willReturn(1024);
        given(embedding.embed("실패할 내용")).willThrow(new RuntimeException("Ollama down"));
        given(embedding.embed("성공할 내용")).willReturn(vector(1024));

        worker.embedPendingBatches();

        verify(store, never()).save(eq(bad), any());
        verify(store).save(eq(good), any());
    }

    @Test
    void noPendingBatchesDoesNothing() {
        given(batches.findPendingClosed()).willReturn(List.of());

        worker.embedPendingBatches();

        verify(embedding, never()).embed(anyString());
        verify(store, never()).save(any(), any());
    }
}
