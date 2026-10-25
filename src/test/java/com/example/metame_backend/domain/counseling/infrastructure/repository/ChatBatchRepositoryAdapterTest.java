package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({ChatBatchRepositoryAdapter.class})
class ChatBatchRepositoryAdapterTest {

    @Autowired ChatBatchRepositoryAdapter batches;

    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final LocalDateTime t0 = LocalDateTime.of(2026, 10, 20, 10, 0);

    private ChatBatch batch(UUID sideThreadId, ChatBatchStatus status, LocalDateTime updatedAt) {
        return batches.save(ChatBatch.builder().batchId(UUID.randomUUID()).sessionId(sessionId).branchId(branchId)
                .sideThreadId(sideThreadId).status(status).embeddingState(BatchEmbeddingState.PENDING)
                .createdAt(t0).updatedAt(updatedAt).build());
    }

    @Test
    void openBatchLookupSeparatesMainStreamFromSideThreads() {
        UUID thread = UUID.randomUUID();
        ChatBatch main = batch(null, ChatBatchStatus.OPEN, t0);
        ChatBatch side = batch(thread, ChatBatchStatus.OPEN, t0);

        assertThat(batches.findOpenBatch(branchId, null)).map(ChatBatch::getBatchId).contains(main.getBatchId());
        assertThat(batches.findOpenBatch(branchId, thread)).map(ChatBatch::getBatchId).contains(side.getBatchId());
    }

    @Test
    void closedBatchIsNotReturnedAsOpen() {
        batch(null, ChatBatchStatus.CLOSED, t0);

        assertThat(batches.findOpenBatch(branchId, null)).isEmpty();
    }

    @Test
    void openLookupIsScopedToTheBranch() {
        batch(null, ChatBatchStatus.OPEN, t0);

        assertThat(batches.findOpenBatch(UUID.randomUUID(), null)).isEmpty();
    }

    @Test
    void messagesComeBackInSequenceOrderEvenIfInsertedOutOfOrder() {
        ChatBatch b = batch(null, ChatBatchStatus.OPEN, t0);
        UUID second = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        batches.addMessage(b.getBatchId(), second, 2);
        batches.addMessage(b.getBatchId(), first, 1);

        assertThat(batches.findMessageIds(b.getBatchId())).containsExactly(first, second);
        assertThat(batches.countMessages(b.getBatchId())).isEqualTo(2);
    }

    @Test
    void pendingListHasOnlyClosedPendingBatchesOldestFirst() {
        ChatBatch newer = batch(null, ChatBatchStatus.CLOSED, t0.plusHours(2));
        ChatBatch older = batch(null, ChatBatchStatus.CLOSED, t0.plusHours(1));
        batch(null, ChatBatchStatus.OPEN, t0);

        List<UUID> pending = batches.findPendingClosed().stream().map(ChatBatch::getBatchId).toList();

        assertThat(pending).containsExactly(older.getBatchId(), newer.getBatchId());
    }

    @Test
    void pendingListExcludesBatchesAlreadyEmbedded() {
        batch(null, ChatBatchStatus.CLOSED, t0);
        // embedding_state가 DONE인 배치는 조회되지 않는다 (JPA 엔티티로 직접 갱신)
        ChatBatch done = batches.save(ChatBatch.builder().batchId(UUID.randomUUID()).sessionId(sessionId)
                .branchId(branchId).status(ChatBatchStatus.CLOSED).embeddingState(BatchEmbeddingState.DONE)
                .createdAt(t0).updatedAt(t0).build());

        assertThat(batches.findPendingClosed()).extracting(ChatBatch::getBatchId).doesNotContain(done.getBatchId());
    }
}
