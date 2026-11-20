package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSideThreadRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.CrisisLogPort;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisResponses;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatSideThreadServiceTest {
    @Mock ChatSideThreadRepositoryPort sideThreads;
    @Mock ChatSessionRepositoryPort sessions;
    @Mock GetChatSessionUseCase getSession;
    @Mock SendChatMessageUseCase chatMessages;
    @Mock CounselingAIPort counselingAI;
    @Mock UserStylePort userStyles;
    @Mock MemoryRetrievalUseCase memories;
    @Mock CrisisLogPort crisisLogs;
    ChatSideThreadService service;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final UUID anchorId = UUID.randomUUID();
    final UUID threadId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        service = new ChatSideThreadService(sideThreads, sessions, getSession, chatMessages, counselingAI, userStyles,
                memories, new CrisisGate(crisisLogs));
        lenient().when(sessions.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session()));
        lenient().when(sideThreads.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(sideThreads.countByBranchId(branchId)).thenReturn(0L);
    }

    @Nested
    class Create {

        @Test
        void createsThreadAnchoredAtMessageInTheBranch() {
            ChatSideThread created = service.createSideThread(userId, sessionId, branchId, anchorId);

            assertThat(created.getBranchId()).isEqualTo(branchId);
            assertThat(created.getAnchorMessageId()).isEqualTo(anchorId);
            assertThat(created.getSessionId()).isEqualTo(sessionId);
            verify(chatMessages).listContextUntil(userId, sessionId, branchId, anchorId);
        }

        @Test
        void sessionLockedAndAnchorValidatedBeforeCountingAndSaving() {
            service.createSideThread(userId, sessionId, branchId, anchorId);

            InOrder order = inOrder(sessions, chatMessages, sideThreads);
            order.verify(sessions).findByIdForUpdate(sessionId);
            order.verify(chatMessages).listContextUntil(userId, sessionId, branchId, anchorId);
            order.verify(sideThreads).countByBranchId(branchId);
            order.verify(sideThreads).save(any());
        }

        @Test
        void perBranchLimitBoundary_19ExistingAllowed_20Rejected() {
            lenient().when(sideThreads.countByBranchId(branchId)).thenReturn((long) CounselingLimits.MAX_SIDE_THREADS_PER_BRANCH - 1);
            service.createSideThread(userId, sessionId, branchId, anchorId);
            verify(sideThreads).save(any());

            lenient().when(sideThreads.countByBranchId(branchId)).thenReturn((long) CounselingLimits.MAX_SIDE_THREADS_PER_BRANCH);
            assertError(() -> service.createSideThread(userId, sessionId, branchId, anchorId),
                    ErrorCode.COUNSELING_LIMIT_EXCEEDED);
            verify(sideThreads, org.mockito.Mockito.times(1)).save(any());
        }

        @Test
        void anchorOutsideBranchPathStoresNothing() {
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId))
                    .willThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

            assertError(() -> service.createSideThread(userId, sessionId, branchId, anchorId), ErrorCode.RESOURCE_NOT_FOUND);
            verify(sideThreads, never()).save(any());
        }

        @Test
        void missingSessionAtLockIsNotFound() {
            given(sessions.findByIdForUpdate(sessionId)).willReturn(Optional.empty());

            assertError(() -> service.createSideThread(userId, sessionId, branchId, anchorId), ErrorCode.RESOURCE_NOT_FOUND);
            verify(sideThreads, never()).save(any());
        }

        @Test
        void otherUsersSessionIsRejectedBeforeLocking() {
            given(getSession.getSession(userId, sessionId)).willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            assertError(() -> service.createSideThread(userId, sessionId, branchId, anchorId), ErrorCode.FORBIDDEN);
            verify(sessions, never()).findByIdForUpdate(any());
        }
    }

    @Nested
    class Reply {

        @Test
        void replyContextIsBranchPathUntilAnchorPlusThreadMessages() {
            ChatMessageResult userMessage = result(ChatRole.USER, "새 질문");
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.USER, "새 질문")).willReturn(userMessage);
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId))
                    .willReturn(List.of(result(ChatRole.USER, "원래 질문"), result(ChatRole.ASSISTANT, "원래 답")));
            given(chatMessages.listThreadMessages(userId, sessionId, threadId)).willReturn(List.of(userMessage));
            given(counselingAI.generateReply(any(), any(), any())).willReturn("사이드 답");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.ASSISTANT, "사이드 답"))
                    .willReturn(result(ChatRole.ASSISTANT, "사이드 답"));

            var reply = service.sendUserMessage(userId, sessionId, threadId, "새 질문");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.CREATED);
            verify(counselingAI).generateReply(eq(List.of(
                    new CounselingAIPort.Turn(ChatRole.USER, "원래 질문"),
                    new CounselingAIPort.Turn(ChatRole.ASSISTANT, "원래 답"),
                    new CounselingAIPort.Turn(ChatRole.USER, "새 질문"))), any(), any());
        }

        @Test
        void contextIsCappedAtTwentyMostRecentTurns() {
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            ChatMessageResult userMessage = result(ChatRole.USER, "q");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.USER, "q")).willReturn(userMessage);
            List<ChatMessageResult> context = new ArrayList<>();
            for (int i = 0; i < 25; i++) {
                context.add(result(i % 2 == 0 ? ChatRole.USER : ChatRole.ASSISTANT, "c" + i));
            }
            given(chatMessages.listContextUntil(userId, sessionId, branchId, anchorId)).willReturn(context);
            given(chatMessages.listThreadMessages(userId, sessionId, threadId)).willReturn(List.of(userMessage));
            given(counselingAI.generateReply(any(), any(), any())).willReturn("ok");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.ASSISTANT, "ok"))
                    .willReturn(result(ChatRole.ASSISTANT, "ok"));

            service.sendUserMessage(userId, sessionId, threadId, "q");

            verify(counselingAI).generateReply(argThatSize(CounselingLimits.MAX_HISTORY), any(), any());
        }

        @Test
        void aiFailureKeepsUserMessageAndReportsFailed() {
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            ChatMessageResult userMessage = result(ChatRole.USER, "q");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.USER, "q")).willReturn(userMessage);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(chatMessages.listThreadMessages(any(), any(), any())).willReturn(List.of(userMessage));
            given(counselingAI.generateReply(any(), any(), any())).willThrow(new RuntimeException("down"));

            var reply = service.sendUserMessage(userId, sessionId, threadId, "q");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.FAILED);
            assertThat(reply.userMessage()).isEqualTo(userMessage);
            assertThat(reply.assistantMessage()).isNull();
            verify(chatMessages, never()).saveToThread(any(), any(), any(), any(), eq(ChatRole.ASSISTANT), any());
        }

        @Test
        void blankAiReplyIsAFailureAndNoAssistantMessageIsSaved() {
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            ChatMessageResult userMessage = result(ChatRole.USER, "q");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.USER, "q")).willReturn(userMessage);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(chatMessages.listThreadMessages(any(), any(), any())).willReturn(List.of(userMessage));
            given(counselingAI.generateReply(any(), any(), any())).willReturn("  ");

            var reply = service.sendUserMessage(userId, sessionId, threadId, "q");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.FAILED);
            verify(chatMessages, never()).saveToThread(any(), any(), any(), any(), eq(ChatRole.ASSISTANT), any());
        }

        @Test
        void validationErrorFromSavePropagatesAndAiIsNeverCalled() {
            // 길이·공백 검증은 저장 단계(ChatMessageService)가 한다. 여기서는 그 오류가 AI 호출 전에 그대로 전달되는지 본다.
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            given(getSession.getSession(userId, sessionId)).willReturn(session());
            given(chatMessages.saveToThread(any(), any(), any(), any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.INVALID_REQUEST));

            assertError(() -> service.sendUserMessage(userId, sessionId, threadId, " "), ErrorCode.INVALID_REQUEST);
            verify(counselingAI, never()).generateReply(any(), any(), any());
        }

        @Test
        void otherUsersThreadIsForbidden() {
            UUID intruder = UUID.randomUUID();
            given(getSession.getSession(intruder, sessionId)).willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            assertError(() -> service.sendUserMessage(intruder, sessionId, threadId, "q"), ErrorCode.FORBIDDEN);
            verify(counselingAI, never()).generateReply(any(), any(), any());
        }

        @Test
        void threadFromAnotherSessionIsForbidden() {
            ChatSideThread foreign = ChatSideThread.builder().sideThreadId(threadId).sessionId(UUID.randomUUID())
                    .branchId(branchId).anchorMessageId(anchorId).createdAt(LocalDateTime.now()).build();
            given(sideThreads.findById(threadId)).willReturn(Optional.of(foreign));

            assertError(() -> service.sendUserMessage(userId, sessionId, threadId, "q"), ErrorCode.FORBIDDEN);
        }

        @Test
        void unknownThreadIsNotFound() {
            given(sideThreads.findById(threadId)).willReturn(Optional.empty());

            assertError(() -> service.sendUserMessage(userId, sessionId, threadId, "q"), ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void listMessagesChecksOwnershipAndDelegates() {
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            given(chatMessages.listThreadMessages(userId, sessionId, threadId)).willReturn(List.of(result(ChatRole.USER, "t")));

            assertThat(service.listMessages(userId, sessionId, threadId)).hasSize(1);
        }

        @Test
        void listMessagesForUnknownThreadIsNotFound() {
            given(sideThreads.findById(threadId)).willReturn(Optional.empty());

            assertError(() -> service.listMessages(userId, sessionId, threadId), ErrorCode.RESOURCE_NOT_FOUND);
            verify(chatMessages, never()).listThreadMessages(any(), any(), any());
        }
    }

    @Nested
    class Crisis {

        @Test
        void inputCrisisNeverReachesTheModelAndSavesTheSafetyReply() {
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            ChatMessageResult userMessage = result(ChatRole.USER, "요즘 죽고 싶어");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.USER, "요즘 죽고 싶어"))
                    .willReturn(userMessage);
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.ASSISTANT,
                    CrisisResponses.SAFE_REPLY)).willReturn(result(ChatRole.ASSISTANT, CrisisResponses.SAFE_REPLY));

            var reply = service.sendUserMessage(userId, sessionId, threadId, "요즘 죽고 싶어");

            assertThat(reply.replyStatus()).isEqualTo(ReplyStatus.CREATED);
            assertThat(reply.assistantMessage().content()).isEqualTo(CrisisResponses.SAFE_REPLY);
            verify(counselingAI, never()).generateReply(any(), any(), any());
            verify(crisisLogs).record(userId, "죽고싶", CrisisStage.INPUT, CrisisAction.SAFE_RESPONSE);
        }

        @Test
        void outputCrisisReplacesTheModelAnswerAndIsLogged() {
            given(sideThreads.findById(threadId)).willReturn(Optional.of(thread()));
            ChatMessageResult userMessage = result(ChatRole.USER, "회사가 힘들어");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.USER, "회사가 힘들어"))
                    .willReturn(userMessage);
            given(chatMessages.listContextUntil(any(), any(), any(), any())).willReturn(List.of());
            given(chatMessages.listThreadMessages(any(), any(), any())).willReturn(List.of(userMessage));
            given(counselingAI.generateReply(any(), any(), any())).willReturn("자살을 생각해 볼 수도 있어요");
            given(chatMessages.saveToThread(userId, sessionId, branchId, threadId, ChatRole.ASSISTANT,
                    CrisisResponses.SAFE_REPLY)).willReturn(result(ChatRole.ASSISTANT, CrisisResponses.SAFE_REPLY));

            var reply = service.sendUserMessage(userId, sessionId, threadId, "회사가 힘들어");

            assertThat(reply.assistantMessage().content()).isEqualTo(CrisisResponses.SAFE_REPLY);
            verify(chatMessages, never()).saveToThread(any(), any(), any(), any(), eq(ChatRole.ASSISTANT),
                    eq("자살을 생각해 볼 수도 있어요"));
            verify(crisisLogs).record(userId, "자살", CrisisStage.OUTPUT, CrisisAction.AI_BLOCKED);
        }
    }

    // ---------- helpers ----------

    private ChatSideThread thread() {
        return ChatSideThread.builder().sideThreadId(threadId).sessionId(sessionId).branchId(branchId)
                .anchorMessageId(anchorId).createdAt(LocalDateTime.now()).build();
    }

    private ChatSession session() {
        return ChatSession.builder().sessionId(sessionId).userId(userId).title("t")
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
    }

    private ChatMessageResult result(ChatRole role, String content) {
        return new ChatMessageResult(ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(sessionId)
                .branchId(branchId).sideThreadId(threadId).role(role).createdAt(LocalDateTime.now()).build(), content);
    }

    private static List<CounselingAIPort.Turn> argThatSize(int size) {
        return org.mockito.ArgumentMatchers.argThat(turns -> turns.size() == size);
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected));
    }
}
