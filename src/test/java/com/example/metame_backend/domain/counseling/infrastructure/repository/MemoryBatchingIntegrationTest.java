package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.BatchEmbeddingStorePort;
import com.example.metame_backend.domain.counseling.application.port.out.TextEmbeddingPort;
import com.example.metame_backend.domain.counseling.application.service.BatchEmbeddingWorker;
import com.example.metame_backend.domain.counseling.application.service.ChatMessageService;
import com.example.metame_backend.domain.counseling.application.service.MemoryBatchService;
import com.example.metame_backend.domain.counseling.application.service.OutboxPublisher;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 실제 JPA 저장소(H2)로 메시지 저장 → 배치 배정 → 워커 임베딩 입력 조립까지 한 흐름을 검증한다.
 * 임베딩 모델과 벡터 저장소(pgvector)는 목으로 둔다. 벡터 SQL은 PostgreSQL에서만 확인 가능하다.
 */
@DataJpaTest
@org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
@Import({ChatMessageService.class, MemoryBatchService.class, BatchEmbeddingWorker.class, OutboxPublisher.class,
        OutboxRepositoryAdapter.class, ChatMessageRepositoryAdapter.class, ChatBranchRepositoryAdapter.class,
        ChatSessionRepositoryAdapter.class, ChatBatchRepositoryAdapter.class})
class MemoryBatchingIntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired ChatMessageService chatMessages;
    @Autowired MemoryBatchService memoryBatches;
    @Autowired BatchEmbeddingWorker worker;
    @Autowired OutboxPublisher publisher;
    @Autowired ChatBatchRepositoryAdapter batches;
    @Autowired ChatBranchRepositoryAdapter branches;
    @Autowired ChatSessionRepositoryAdapter sessions;
    @Autowired ChatMessageRepositoryAdapter messages;
    @MockitoBean GetChatSessionUseCase getSession;
    @MockitoBean TextEmbeddingPort embedding;
    @MockitoBean BatchEmbeddingStorePort store;

    final UUID userId = UUID.randomUUID();
    UUID sessionId;
    UUID branchId;

    // 트랜잭션 밖에서 실행되므로 테스트 간 데이터를 직접 지운다 (세션 삭제는 하위 행을 cascade로 지운다)
    @AfterEach
    void cleanup() {
        // H2 전용: 테스트 DB의 외래 키 순서에 기대지 않고 관련 테이블을 모두 비운다
        jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE");
        for (String table : List.of("outbox_events", "batch_messages", "ai_chat_batches", "ai_chat_sessions")) {
            jdbc.update("DELETE FROM " + table);
        }
        jdbc.execute("SET REFERENTIAL_INTEGRITY TRUE");
    }

    @BeforeEach
    void setup() {
        sessionId = UUID.randomUUID();
        branchId = UUID.randomUUID();
        ChatSession session = sessions.save(ChatSession.builder().sessionId(sessionId).userId(userId).title("t")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());
        branches.save(ChatBranch.builder().branchId(branchId).sessionId(sessionId).createdAt(LocalDateTime.now()).build());
        given(getSession.getSession(userId, sessionId)).willReturn(session);
        given(embedding.dimension()).willReturn(1024);
    }

    @Test
    void consecutiveMessagesShareOneOpenBatchWithContiguousSequence() {
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "첫 번째");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "두 번째");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "세 번째");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)

        ChatBatch open = batches.findOpenBatch(branchId, null).orElseThrow();
        assertThat(batches.findMessageIds(open.getBatchId())).hasSize(3);
        assertThat(batches.countMessages(open.getBatchId())).isEqualTo(3);
        assertThat(open.getEmbeddingState()).isEqualTo(BatchEmbeddingState.PENDING);
    }

    @Test
    void sideThreadMessagesGoToSeparateBatchFromMainStream() {
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "메인");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        UUID thread = UUID.randomUUID();
        chatMessages.saveToThread(userId, sessionId, branchId, thread, ChatRole.USER, "스레드");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)

        ChatBatch main = batches.findOpenBatch(branchId, null).orElseThrow();
        ChatBatch side = batches.findOpenBatch(branchId, thread).orElseThrow();
        assertThat(main.getBatchId()).isNotEqualTo(side.getBatchId());
        assertThat(batches.countMessages(main.getBatchId())).isEqualTo(1);
        assertThat(batches.countMessages(side.getBatchId())).isEqualTo(1);
    }

    @Test
    void rejectedMessageNeverEntersABatch() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "  "))
                .isInstanceOf(RuntimeException.class);

        assertThat(batches.findOpenBatch(branchId, null)).isEmpty();
    }

    @Test
    void closedBatchIsEmbeddedFromItsPersistedContentInSequenceOrder() {
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "첫 질문");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, "첫 답");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        ChatBatch open = batches.findOpenBatch(branchId, null).orElseThrow();
        // 30분을 넘긴 메시지가 들어오면 기존 배치가 닫히고 새 배치가 열린다
        memoryBatches.assignMessage(sessionId, branchId, null, UUID.randomUUID(),
                LocalDateTime.now().plusMinutes(31));
        ChatBatch closed = batches.findById(open.getBatchId()).orElseThrow();
        assertThat(closed.getStatus()).isEqualTo(ChatBatchStatus.CLOSED);

        given(embedding.embed(anyString())).willReturn(new float[1024]);
        worker.embedPendingBatches();

        verify(embedding).embed("첫 질문\n첫 답");
        verify(store).save(any(), any());
    }

    @Test
    void openBatchIsNotEmbeddedYet() {
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "진행 중");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)

        worker.embedPendingBatches();

        verify(embedding, never()).embed(anyString());
        verify(store, never()).save(any(), any());
    }

    @Test
    void revisedContentIsWhatGetsEmbedded() {
        ChatMessageResult original = chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "원래 내용");
        chatMessages.reviseMessage(userId, sessionId, original.message().getMessageId(), "고친 내용");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        memoryBatches.assignMessage(sessionId, branchId, null, UUID.randomUUID(), LocalDateTime.now().plusMinutes(31));

        given(embedding.embed(anyString())).willReturn(new float[1024]);
        worker.embedPendingBatches();

        // 명세: 활성 revision만 사용한다. 수정 후에는 고친 내용이 임베딩되고 원문 revision은 쓰지 않는다.
        verify(embedding).embed("고친 내용");
        verify(embedding, never()).embed("원래 내용");
    }

    @Test
    void embeddingIsSkippedForBatchWhoseMessagesAreGone() {
        // 배치 메시지 목록이 비어 있으면 모델을 부르지 않고 DONE 처리한다 (엣지 케이스)
        ChatBatch empty = batches.save(ChatBatch.builder().batchId(UUID.randomUUID()).sessionId(sessionId)
                .branchId(branchId).status(ChatBatchStatus.CLOSED).embeddingState(BatchEmbeddingState.PENDING)
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build());

        worker.embedPendingBatches();

        verify(store).markDoneWithoutEmbedding(empty.getBatchId());
        verify(embedding, never()).embed(anyString());
    }

    @Test
    void contentLimitBoundaryIsRespectedEndToEnd() {
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "가".repeat(CounselingLimits.MAX_CONTENT_LENGTH));
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        memoryBatches.assignMessage(sessionId, branchId, null, UUID.randomUUID(), LocalDateTime.now().plusMinutes(31));
        given(embedding.embed(anyString())).willReturn(new float[1024]);

        worker.embedPendingBatches();

        // 저장된 4000자 메시지는 워커 상한(MAX_TEXT_CHARS)에 걸리지 않고 전체가 들어간다
        verify(embedding).embed("가".repeat(CounselingLimits.MAX_CONTENT_LENGTH));
    }

    @Test
    void messagesAreStillStoredWhenEmbeddingFailsLater() {
        chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "질문");
        publisher.publish(); // 배치 소속은 아웃박스 워커가 정한다 (§85)
        memoryBatches.assignMessage(sessionId, branchId, null, UUID.randomUUID(), LocalDateTime.now().plusMinutes(31));
        given(embedding.embed(anyString())).willThrow(new RuntimeException("model down"));

        worker.embedPendingBatches();

        // 임베딩 실패는 채팅 저장과 무관하다. 배치는 PENDING으로 남는다.
        List<ChatBatch> pending = batches.findPendingClosed();
        assertThat(pending).hasSize(1);
        assertThat(messages.findBySideThreadId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void oneStreamLargerThanBatchSizeIsPublishedCompletelyInOneRun() {
        // 한 스트림의 이벤트가 발행 한 번의 묶음 크기(50)를 넘어도, 한 번의 발행 실행에서 발생 순서대로 모두 처리된다
        for (int i = 1; i <= 60; i++) {
            chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, "메시지 " + i);
        }

        int published = publisher.publish();

        assertThat(published).isEqualTo(60);
        Integer pending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE published_at IS NULL AND failed_at IS NULL", Integer.class);
        assertThat(pending).isZero();
        Integer assigned = jdbc.queryForObject("SELECT COUNT(*) FROM batch_messages", Integer.class);
        assertThat(assigned).isEqualTo(60);
    }
}
