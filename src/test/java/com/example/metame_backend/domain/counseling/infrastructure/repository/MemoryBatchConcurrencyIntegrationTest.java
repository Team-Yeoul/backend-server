package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.service.MemoryBatchService;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 같은 스트림에 동시에 들어오는 메시지가 배치를 두 개 열지 않는지 실제 DB 트랜잭션으로 확인한다.
 * 테스트 클래스는 트랜잭션을 열지 않아서 각 요청이 독립 트랜잭션으로 커밋된다.
 */
@DataJpaTest
@Import({MemoryBatchService.class, ChatBatchRepositoryAdapter.class, ChatSessionRepositoryAdapter.class,
        ChatBranchRepositoryAdapter.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MemoryBatchConcurrencyIntegrationTest {

    @Autowired MemoryBatchService memoryBatches;
    @Autowired ChatBatchRepositoryAdapter batches;
    @Autowired ChatSessionRepositoryAdapter sessions;
    @Autowired ChatBranchRepositoryAdapter branches;

    @Test
    void concurrentMessagesOnOneStreamShareOneOpenBatchAndUniqueSequences() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        sessions.save(ChatSession.builder().sessionId(sessionId).userId(userId).title("동시성")
                .createdAt(now).updatedAt(now).build());
        branches.save(ChatBranch.builder().branchId(branchId).sessionId(sessionId).createdAt(now).build());

        int attempts = 20;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < attempts; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    memoryBatches.assignMessage(sessionId, branchId, null, UUID.randomUUID(), LocalDateTime.now());
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        ChatBatch open = batches.findOpenBatch(branchId, null).orElseThrow();
        assertThat(open.getStatus()).isEqualTo(ChatBatchStatus.OPEN);
        assertThat(batches.countMessages(open.getBatchId())).isEqualTo(attempts);
        assertThat(batches.findMessageIds(open.getBatchId())).hasSize(attempts).doesNotHaveDuplicates();
    }
}
