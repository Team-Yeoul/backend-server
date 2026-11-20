package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.ChatSideThreadUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase.TempChatSaveMode;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.CrisisLogPort;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.application.port.out.TempChatStorePort;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.domain.counseling.domain.TempChatThread;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisResponses;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase.RetrievedMemory;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TempChatServiceTest {
    @Mock GetChatSessionUseCase getSession;
    @Mock SendChatMessageUseCase chatMessages;
    @Mock ChatBranchUseCase chatBranches;
    @Mock ChatSideThreadUseCase sideThreads;
    @Mock CounselingAIPort counselingAI;
    @Mock UserStylePort userStyles;
    @Mock MemoryRetrievalUseCase memories;
    @Mock CrisisLogPort crisisLogs;

    final InMemoryTempChatStore store = new InMemoryTempChatStore();
    TempChatService service;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final UUID anchorId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        TransactionTemplate tx = mock(TransactionTemplate.class);
        lenient().when(tx.execute(any())).thenAnswer(inv -> inv.<TransactionCallback<Object>>getArgument(0).doInTransaction(null));
        org.mockito.BDDMockito.lenient().when(memories.search(any(), any(), anyInt()))
                .thenReturn(new MemoryRetrievalUseCase.RetrievalResult(QueryType.OPEN_CONVERSATION, List.of()));
        service = new TempChatService(store, getSession, chatMessages, chatBranches, sideThreads, counselingAI, userStyles,
                memories, new CrisisGate(crisisLogs), tx);
    }

    // ---------- start ----------

    @Nested
    class Start {

        @Test
        void startStoresEmptyThreadAndCountsItForTheUser() {
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId)).willReturn(List.of());

            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);

            assertThat(thread.turns()).isEmpty();
            assertThat(store.find(thread.tempChatId())).isPresent();
            assertThat(store.countActiveByUser(userId)).isEqualTo(1);
        }

        @Test
        void activeTempChatLimitBoundary_4ExistingAllowed_5Rejected() {
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId)).willReturn(List.of());
            for (int i = 0; i < CounselingLimits.MAX_ACTIVE_TEMP_CHATS_PER_USER - 1; i++) {
                service.start(userId, sessionId, branchId, anchorId);
            }
            assertThat(store.countActiveByUser(userId)).isEqualTo(CounselingLimits.MAX_ACTIVE_TEMP_CHATS_PER_USER - 1);

            // 한 개 더 (5번째)는 허용
            service.start(userId, sessionId, branchId, anchorId);
            // 6번째는 거절
            assertError(() -> service.start(userId, sessionId, branchId, anchorId), ErrorCode.COUNSELING_LIMIT_EXCEEDED);
            assertThat(store.countActiveByUser(userId)).isEqualTo(CounselingLimits.MAX_ACTIVE_TEMP_CHATS_PER_USER);
        }

        @Test
        void limitIsPerUser_otherUserIsNotAffected() {
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            for (int i = 0; i < CounselingLimits.MAX_ACTIVE_TEMP_CHATS_PER_USER; i++) {
                service.start(userId, sessionId, branchId, anchorId);
            }
            UUID other = UUID.randomUUID();
            service.start(other, sessionId, branchId, anchorId);
            assertThat(store.countActiveByUser(other)).isEqualTo(1);
        }

        @Test
        void invalidAnchorStoresNothing() {
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId))
                    .willThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

            assertError(() -> service.start(userId, sessionId, branchId, anchorId), ErrorCode.RESOURCE_NOT_FOUND);
            assertThat(store.countActiveByUser(userId)).isZero();
        }

        @Test
        void concurrentStartsByOneUserNeverExceedTheLimit() throws Exception {
            // 같은 사용자의 동시 시작은 사용자 잠금으로 직렬화된다. 한도를 넘는 저장은 없어야 한다.
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            int attempts = 20;
            ExecutorService pool = Executors.newFixedThreadPool(attempts);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Object>> results = new ArrayList<>();
            for (int i = 0; i < attempts; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        return service.start(userId, sessionId, branchId, anchorId);
                    } catch (BusinessException e) {
                        return e.getErrorCode();
                    }
                }));
            }
            start.countDown();
            pool.shutdown();
            assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();

            long created = results.stream().filter(f -> ioGet(f) instanceof TempChatThread).count();
            long busyOrLimit = results.stream().filter(f -> ioGet(f) instanceof ErrorCode).count();
            assertThat(created).isLessThanOrEqualTo(CounselingLimits.MAX_ACTIVE_TEMP_CHATS_PER_USER);
            assertThat(created + busyOrLimit).isEqualTo(attempts);
            assertThat(store.countActiveByUser(userId)).isEqualTo((int) created);
        }
    }

    // ---------- send ----------

    @Nested
    class SendUserMessage {

        @Test
        void replyUsesBranchContextUpToAnchorThenTempTurns() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId))
                    .willReturn(List.of(result(ChatRole.USER, "원래 질문"), result(ChatRole.ASSISTANT, "원래 답")));
            given(counselingAI.generateReply(any(), any(), any())).willReturn("임시 답변");

            var reply = service.sendUserMessage(userId, sessionId, thread.tempChatId(), "임시 질문");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.CREATED);
            assertThat(reply.assistantTurn().content()).isEqualTo("임시 답변");
            verify(counselingAI).generateReply(eq(List.of(
                    new CounselingAIPort.Turn(ChatRole.USER, "원래 질문"),
                    new CounselingAIPort.Turn(ChatRole.ASSISTANT, "원래 답"),
                    new CounselingAIPort.Turn(ChatRole.USER, "임시 질문"))), any(), any());
            assertThat(store.find(thread.tempChatId()).orElseThrow().turns()).hasSize(2);
        }

        @Test
        void replyReceivesRecalledMemoriesForTheLatestTempMessage() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(memories.search(userId, "임시 질문", null, MemoryRecall.MAX_RECALLED_MEMORIES))
                    .willReturn(new MemoryRetrievalUseCase.RetrievalResult(QueryType.OPEN_CONVERSATION, List.of(new RetrievedMemory("혼자 생각을 정리하는 편이다", null, 0.8, 0.5))));
            given(counselingAI.generateReply(any(), any(), any())).willReturn("답");

            service.sendUserMessage(userId, sessionId, thread.tempChatId(), "임시 질문");

            verify(counselingAI).generateReply(any(), any(), eq(List.of("혼자 생각을 정리하는 편이다")));
        }

        @Test
        void replyTrimsWhitespaceFromTheModelOutput() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(counselingAI.generateReply(any(), any(), any())).willReturn("  답변  ");

            var reply = service.sendUserMessage(userId, sessionId, thread.tempChatId(), "질문");

            assertThat(reply.assistantTurn().content()).isEqualTo("답변");
        }

        @Test
        void aiFailureKeepsUserTurnSoItIsNotLost() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId)).willReturn(List.of());
            given(counselingAI.generateReply(any(), any(), any())).willThrow(new RuntimeException("LLM down"));

            var reply = service.sendUserMessage(userId, sessionId, thread.tempChatId(), "잃으면 안 되는 질문");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.FAILED);
            assertThat(reply.assistantTurn()).isNull();
            assertThat(store.find(thread.tempChatId()).orElseThrow().turns()).hasSize(1);
        }

        @Test
        void blankAiReplyIsTreatedAsFailure() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(counselingAI.generateReply(any(), any(), any())).willReturn("   ");

            var reply = service.sendUserMessage(userId, sessionId, thread.tempChatId(), "질문");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.FAILED);
            assertThat(store.find(thread.tempChatId()).orElseThrow().turns()).hasSize(1);
        }

        @Test
        void contentBoundary_4000Allowed_4001Rejected_blankRejected() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(counselingAI.generateReply(any(), any(), any())).willReturn("ok");

            service.sendUserMessage(userId, sessionId, thread.tempChatId(), "가".repeat(CounselingLimits.MAX_CONTENT_LENGTH));
            assertError(() -> service.sendUserMessage(userId, sessionId, thread.tempChatId(),
                    "가".repeat(CounselingLimits.MAX_CONTENT_LENGTH + 1)), ErrorCode.INVALID_REQUEST);
            assertError(() -> service.sendUserMessage(userId, sessionId, thread.tempChatId(), "   "), ErrorCode.INVALID_REQUEST);
            assertError(() -> service.sendUserMessage(userId, sessionId, thread.tempChatId(), null), ErrorCode.INVALID_REQUEST);
        }

        @Test
        void turnLimitBoundary_exchangeThatFitsIsAllowed_nextOneIsRejectedBeforeAiCall() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(counselingAI.generateReply(any(), any(), any())).willReturn("ok");
            // 38턴(19교환)을 채워 두면 다음 교환(2턴)은 정확히 40턴이 되어 허용된다
            fillTurns(thread.tempChatId(), CounselingLimits.MAX_TURNS_PER_TEMP_CHAT - 2);

            service.sendUserMessage(userId, sessionId, thread.tempChatId(), "마지막 허용 질문");
            assertThat(store.find(thread.tempChatId()).orElseThrow().turns()).hasSize(CounselingLimits.MAX_TURNS_PER_TEMP_CHAT);

            // 41턴이 되는 교환은 AI를 부르기 전에 거절
            org.mockito.Mockito.clearInvocations(counselingAI);
            assertError(() -> service.sendUserMessage(userId, sessionId, thread.tempChatId(), "넘치는 질문"),
                    ErrorCode.COUNSELING_LIMIT_EXCEEDED);
            verify(counselingAI, never()).generateReply(any(), any(), any());
        }

        @Test
        void turnLimitRejectsOneBelowTheExchangeBoundary() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            // 39턴이면 다음 교환(2턴)이 41턴이 되므로 거절
            fillTurns(thread.tempChatId(), CounselingLimits.MAX_TURNS_PER_TEMP_CHAT - 1);

            assertError(() -> service.sendUserMessage(userId, sessionId, thread.tempChatId(), "질문"),
                    ErrorCode.COUNSELING_LIMIT_EXCEEDED);
            verify(counselingAI, never()).generateReply(any(), any(), any());
        }

        @Test
        void anotherUserOrSessionCannotSend() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);

            assertError(() -> service.sendUserMessage(UUID.randomUUID(), sessionId, thread.tempChatId(), "질문"),
                    ErrorCode.FORBIDDEN);
            assertError(() -> service.sendUserMessage(userId, UUID.randomUUID(), thread.tempChatId(), "질문"),
                    ErrorCode.FORBIDDEN);
            verify(counselingAI, never()).generateReply(any(), any(), any());
        }

        @Test
        void expiredOrUnknownTempChatIsNotFound() {
            assertError(() -> service.sendUserMessage(userId, sessionId, UUID.randomUUID(), "질문"),
                    ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void lockReleasedAfterSuccessAndAfterFailure() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(counselingAI.generateReply(any(), any(), any())).willReturn("ok").willThrow(new RuntimeException());

            service.sendUserMessage(userId, sessionId, thread.tempChatId(), "1");
            assertThat(store.isLocked("temp:" + thread.tempChatId())).isFalse();

            service.sendUserMessage(userId, sessionId, thread.tempChatId(), "2");
            assertThat(store.isLocked("temp:" + thread.tempChatId())).isFalse();
        }

        @Test
        void concurrentSendIsRejectedWhileAnotherRequestHoldsTheLock() throws Exception {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            CountDownLatch inAi = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            given(counselingAI.generateReply(any(), any(), any())).willAnswer(inv -> {
                inAi.countDown();
                release.await(10, TimeUnit.SECONDS);
                return "느린 답변";
            });

            ExecutorService pool = Executors.newSingleThreadExecutor();
            Future<?> first = pool.submit(() -> service.sendUserMessage(userId, sessionId, thread.tempChatId(), "첫 번째"));
            assertThat(inAi.await(10, TimeUnit.SECONDS)).isTrue();

            // 첫 요청이 AI를 기다리는 동안 두 번째 요청은 잠금을 얻지 못해 BUSY
            assertError(() -> service.sendUserMessage(userId, sessionId, thread.tempChatId(), "두 번째"),
                    ErrorCode.COUNSELING_BUSY);

            release.countDown();
            first.get(10, TimeUnit.SECONDS);
            pool.shutdown();
            assertThat(store.find(thread.tempChatId()).orElseThrow().turns()).hasSize(2);
        }
    }

    // ---------- discard ----------

    @Nested
    class Discard {

        @Test
        void discardRemovesTheThreadAndReleasesTheLock() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);

            service.discard(userId, sessionId, thread.tempChatId());

            assertThat(store.find(thread.tempChatId())).isEmpty();
            assertThat(store.countActiveByUser(userId)).isZero();
            assertThat(store.isLocked("temp:" + thread.tempChatId())).isFalse();
        }

        @Test
        void discardDoesNotTouchTheDatabase() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);

            service.discard(userId, sessionId, thread.tempChatId());

            verify(chatMessages, never()).saveToThread(any(), any(), any(), any(), any(), any());
            verify(chatMessages, never()).sendMessage(any(), any(), any(), any(), any());
            verify(chatBranches, never()).createBranch(any(), any(), any());
        }

        @Test
        void anotherUserCannotDiscard() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);

            assertError(() -> service.discard(UUID.randomUUID(), sessionId, thread.tempChatId()), ErrorCode.FORBIDDEN);
            assertThat(store.find(thread.tempChatId())).isPresent();
        }

        @Test
        void discardingTwiceReportsNotFoundTheSecondTime() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            service.discard(userId, sessionId, thread.tempChatId());

            assertError(() -> service.discard(userId, sessionId, thread.tempChatId()), ErrorCode.RESOURCE_NOT_FOUND);
        }
    }

    // ---------- save ----------

    @Nested
    class Save {

        @Test
        void sideThreadModeStoresEveryTurnInTheSourceBranchThreadThenClearsRedis() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            store.save(thread.withTurns(List.of(
                    new TempChatThread.Turn(ChatRole.USER, "q"), new TempChatThread.Turn(ChatRole.ASSISTANT, "a"))));
            UUID sideThreadId = UUID.randomUUID();
            given(sideThreads.createSideThread(userId, sessionId, branchId, anchorId)).willReturn(
                    ChatSideThread.builder().sideThreadId(sideThreadId).sessionId(sessionId).branchId(branchId)
                            .anchorMessageId(anchorId).createdAt(LocalDateTime.now()).build());

            var result = service.save(userId, sessionId, thread.tempChatId(), TempChatSaveMode.SIDE_THREAD);

            assertThat(result.branchId()).isEqualTo(branchId);
            assertThat(result.sideThreadId()).isEqualTo(sideThreadId);
            verify(chatMessages).saveToThread(userId, sessionId, branchId, sideThreadId, ChatRole.USER, "q");
            verify(chatMessages).saveToThread(userId, sessionId, branchId, sideThreadId, ChatRole.ASSISTANT, "a");
            verify(chatBranches, never()).createBranch(any(), any(), any());
            assertThat(store.find(thread.tempChatId())).isEmpty();
            assertThat(store.isLocked("temp:" + thread.tempChatId())).isFalse();
        }

        @Test
        void newBranchModeForksAtAnchorAndStoresTurnsInOrder() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            store.save(thread.withTurns(List.of(
                    new TempChatThread.Turn(ChatRole.USER, "q"), new TempChatThread.Turn(ChatRole.ASSISTANT, "a"))));
            UUID newBranchId = UUID.randomUUID();
            given(chatBranches.createBranch(userId, sessionId, anchorId)).willReturn(
                    ChatBranch.builder().branchId(newBranchId).sessionId(sessionId).createdAt(LocalDateTime.now()).build());

            var result = service.save(userId, sessionId, thread.tempChatId(), TempChatSaveMode.NEW_BRANCH);

            assertThat(result.branchId()).isEqualTo(newBranchId);
            assertThat(result.sideThreadId()).isNull();
            org.mockito.InOrder order = org.mockito.Mockito.inOrder(chatMessages);
            order.verify(chatMessages).sendMessage(userId, sessionId, newBranchId, ChatRole.USER, "q");
            order.verify(chatMessages).sendMessage(userId, sessionId, newBranchId, ChatRole.ASSISTANT, "a");
            assertThat(store.find(thread.tempChatId())).isEmpty();
        }

        @Test
        void failedDatabaseSaveKeepsRedisStateSoTheUserCanRetry() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            store.save(thread.withTurns(List.of(new TempChatThread.Turn(ChatRole.USER, "q"))));
            given(chatBranches.createBranch(userId, sessionId, anchorId))
                    .willThrow(new BusinessException(ErrorCode.COUNSELING_LIMIT_EXCEEDED));

            assertError(() -> service.save(userId, sessionId, thread.tempChatId(), TempChatSaveMode.NEW_BRANCH),
                    ErrorCode.COUNSELING_LIMIT_EXCEEDED);
            assertThat(store.find(thread.tempChatId())).isPresent();
            assertThat(store.isLocked("temp:" + thread.tempChatId())).isFalse();
        }

        @Test
        void savingTwiceOnlyPersistsOnce() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(sideThreads.createSideThread(any(), any(), any(), any())).willReturn(
                    ChatSideThread.builder().sideThreadId(UUID.randomUUID()).sessionId(sessionId).branchId(branchId)
                            .anchorMessageId(anchorId).createdAt(LocalDateTime.now()).build());
            service.save(userId, sessionId, thread.tempChatId(), TempChatSaveMode.SIDE_THREAD);

            assertError(() -> service.save(userId, sessionId, thread.tempChatId(), TempChatSaveMode.SIDE_THREAD),
                    ErrorCode.RESOURCE_NOT_FOUND);
            verify(sideThreads, times(1)).createSideThread(any(), any(), any(), any());
        }

        @Test
        void emptyThreadCanBeSavedAsAnEmptySideThread() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(sideThreads.createSideThread(any(), any(), any(), any())).willReturn(
                    ChatSideThread.builder().sideThreadId(UUID.randomUUID()).sessionId(sessionId).branchId(branchId)
                            .anchorMessageId(anchorId).createdAt(LocalDateTime.now()).build());

            var result = service.save(userId, sessionId, thread.tempChatId(), TempChatSaveMode.SIDE_THREAD);

            assertThat(result.sideThreadId()).isNotNull();
            verify(chatMessages, never()).saveToThread(any(), any(), any(), any(), any(), any());
        }

        @Test
        void anotherUserCannotSave() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);

            assertError(() -> service.save(UUID.randomUUID(), sessionId, thread.tempChatId(), TempChatSaveMode.NEW_BRANCH),
                    ErrorCode.FORBIDDEN);
            verify(chatBranches, never()).createBranch(any(), any(), any());
        }

        @Test
        void saveWhileAnotherRequestHoldsTheLockIsBusy() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            store.forceLock("temp:" + thread.tempChatId());

            assertError(() -> service.save(userId, sessionId, thread.tempChatId(), TempChatSaveMode.NEW_BRANCH),
                    ErrorCode.COUNSELING_BUSY);
            verify(chatBranches, never()).createBranch(any(), any(), any());
            assertThat(store.find(thread.tempChatId())).isPresent();
        }
    }

    // ---------- helpers ----------

    // ---------- 위기 감지 (§83) ----------

    @Nested
    class Crisis {

        @Test
        void inputCrisisNeverReachesTheModelAndKeepsTheSafetyReplyAsATurn() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);

            var reply = service.sendUserMessage(userId, sessionId, thread.tempChatId(), "요즘 자해하고 싶어");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.CREATED);
            assertThat(reply.assistantTurn().content()).isEqualTo(CrisisResponses.SAFE_REPLY);
            verify(counselingAI, never()).generateReply(any(), any(), any());
            verify(crisisLogs).record(userId, "자해", CrisisStage.INPUT, CrisisAction.SAFE_RESPONSE);
            assertThat(store.find(thread.tempChatId()).orElseThrow().turns())
                    .extracting(TempChatThread.Turn::content)
                    .containsExactly("요즘 자해하고 싶어", CrisisResponses.SAFE_REPLY);
        }

        @Test
        void outputCrisisReplacesTheModelAnswerBeforeItIsStored() {
            TempChatThread thread = service.start(userId, sessionId, branchId, anchorId);
            given(counselingAI.generateReply(any(), any(), any())).willReturn("극단적 선택을 생각해 볼 수 있어요");

            var reply = service.sendUserMessage(userId, sessionId, thread.tempChatId(), "힘들어요");

            assertThat(reply.assistantTurn().content()).isEqualTo(CrisisResponses.SAFE_REPLY);
            assertThat(store.find(thread.tempChatId()).orElseThrow().turns())
                    .extracting(TempChatThread.Turn::content)
                    .doesNotContain("극단적 선택을 생각해 볼 수 있어요");
            verify(crisisLogs).record(userId, "극단적선택", CrisisStage.OUTPUT, CrisisAction.AI_BLOCKED);
        }
    }

    private void fillTurns(UUID tempChatId, int count) {
        List<TempChatThread.Turn> turns = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            turns.add(new TempChatThread.Turn(i % 2 == 0 ? ChatRole.USER : ChatRole.ASSISTANT, "t" + i));
        }
        TempChatThread current = store.find(tempChatId).orElseThrow();
        store.save(current.withTurns(turns));
    }

    private static Object ioGet(Future<Object> future) {
        try {
            return future.get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected));
    }

    private ChatMessageResult result(ChatRole role, String content) {
        return new ChatMessageResult(ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(sessionId)
                .branchId(branchId).role(role).build(), content);
    }

    /** 실제 잠금 의미를 흉내 내는 메모리 저장소. Redis 구현과 같은 계약(SET NX, 사용자별 인덱스)을 따른다. */
    static class InMemoryTempChatStore implements TempChatStorePort {
        private final Map<UUID, TempChatThread> threads = new ConcurrentHashMap<>();
        private final Set<String> locks = ConcurrentHashMap.newKeySet();

        @Override public void save(TempChatThread thread) { threads.put(thread.tempChatId(), thread); }
        @Override public Optional<TempChatThread> find(UUID tempChatId) { return Optional.ofNullable(threads.get(tempChatId)); }
        @Override public void delete(UUID tempChatId) { threads.remove(tempChatId); }
        @Override public int countActiveByUser(UUID userId) {
            return (int) threads.values().stream().filter(t -> t.userId().equals(userId)).count();
        }
        @Override public boolean tryLock(String lockName) { return locks.add(lockName); }
        @Override public void unlock(String lockName) { locks.remove(lockName); }
        boolean isLocked(String lockName) { return locks.contains(lockName); }
        void forceLock(String lockName) { locks.add(lockName); }
    }
}
