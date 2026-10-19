package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.service.ChatBranchService;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;

/**
 * 실제 DB 트랜잭션(H2)으로 동시 요청을 재현한다.
 * 테스트 클래스 자체는 트랜잭션을 열지 않는다. 각 요청이 자기 트랜잭션에서 커밋되어야 잠금 경합이 실제로 일어난다.
 */
@DataJpaTest
@Import({ChatBranchService.class, ChatBranchRepositoryAdapter.class, ChatMessageRepositoryAdapter.class,
        ChatSessionRepositoryAdapter.class, ChatSideThreadRepositoryAdapter.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CounselingConcurrencyIntegrationTest {

    @Autowired ChatBranchService chatBranches;
    @Autowired ChatSessionRepositoryAdapter sessions;
    @Autowired ChatMessageRepositoryAdapter messages;
    @Autowired ChatBranchRepositoryAdapter branches;
    @Autowired PlatformTransactionManager txManager;
    @MockitoBean GetChatSessionUseCase getSession;
    @MockitoBean SendChatMessageUseCase chatMessages;

    private final UUID userId = UUID.randomUUID();

    private ChatSession newSession() {
        return sessions.save(ChatSession.builder().sessionId(UUID.randomUUID()).userId(userId).title("동시성")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());
    }

    private ChatMessage committedMessage(ChatSession session, UUID branchId, ChatRole role) {
        return messages.save(ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(session.getSessionId())
                .branchId(branchId).role(role).activeRevisionId(UUID.randomUUID()).createdAt(LocalDateTime.now()).build());
    }

    @Test
    void sessionRowLockBlocksAnotherTransactionUntilTheFirstCommits() throws Exception {
        ChatSession session = newSession();
        TransactionTemplate tx = new TransactionTemplate(txManager);
        CountDownLatch locked = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> holder = pool.submit(() -> tx.executeWithoutResult(status -> {
                sessions.findByIdForUpdate(session.getSessionId());
                locked.countDown();
                sleep(700);
            }));
            assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();

            long started = System.nanoTime();
            tx.executeWithoutResult(status -> sessions.findByIdForUpdate(session.getSessionId()));
            long waitedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

            holder.get(5, TimeUnit.SECONDS);
            // 첫 트랜잭션이 700ms 동안 잠금을 쥐고 있었으므로 두 번째는 그 뒤에야 진행해야 한다
            assertThat(waitedMs).isGreaterThanOrEqualTo(400);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void concurrentBranchCreationNeverExceedsTheSessionLimit() throws Exception {
        ChatSession session = newSession();
        UUID mainBranch = UUID.randomUUID();
        // 기존 브랜치를 한도 바로 아래(49개)까지 채운다
        for (int i = 0; i < CounselingLimits.MAX_BRANCHES_PER_SESSION - 1; i++) {
            branches.save(com.example.metame_backend.domain.counseling.domain.ChatBranch.builder()
                    .branchId(UUID.randomUUID()).sessionId(session.getSessionId()).createdAt(LocalDateTime.now()).build());
        }
        ChatMessage fork = committedMessage(session, mainBranch, ChatRole.USER);
        org.mockito.BDDMockito.given(getSession.getSession(any(), any())).willReturn(session);

        int attempts = 30;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger created = new AtomicInteger();
        AtomicInteger limited = new AtomicInteger();
        try {
            List<Future<?>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < attempts; i++) {
                futures.add(pool.submit((Callable<Void>) () -> {
                    start.await();
                    try {
                        chatBranches.createBranch(userId, session.getSessionId(), fork.getMessageId());
                        created.incrementAndGet();
                    } catch (BusinessException e) {
                        if (e.getErrorCode() == ErrorCode.COUNSELING_LIMIT_EXCEEDED) {
                            limited.incrementAndGet();
                        } else {
                            throw e;
                        }
                    }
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

        // 49개에서 시작해 정확히 1개만 더 만들 수 있다
        assertThat(created.get()).isEqualTo(1);
        assertThat(limited.get()).isEqualTo(attempts - 1);
        assertThat(branches.countBySessionId(session.getSessionId())).isEqualTo(CounselingLimits.MAX_BRANCHES_PER_SESSION);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
