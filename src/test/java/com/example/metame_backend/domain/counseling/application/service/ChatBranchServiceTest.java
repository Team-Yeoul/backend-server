package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase.RegenerationResult;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatBranchServiceTest {
    @Mock ChatBranchRepositoryPort branches;
    @Mock ChatMessageRepositoryPort messages;
    @Mock ChatSessionRepositoryPort sessions;
    @Mock GetChatSessionUseCase getSession;
    @Mock SendChatMessageUseCase chatMessages;
    ChatBranchService service;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID mainBranchId = UUID.randomUUID();

    @BeforeEach
    void setup() {
        service = new ChatBranchService(branches, messages, sessions, getSession, chatMessages);
        // 세션 잠금 대상 세션은 항상 존재한다고 가정 (잠금 실패 케이스는 별도로 검증)
        org.mockito.Mockito.lenient().when(sessions.findByIdForUpdate(sessionId)).thenReturn(Optional.of(session()));
        org.mockito.Mockito.lenient().when(branches.countBySessionId(sessionId)).thenReturn(0L);
        org.mockito.Mockito.lenient().when(branches.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    class CreateBranch {

        @Test
        void forkedBranchPointsToTheBranchThatOwnsTheForkMessage() {
            var fork = message(mainBranchId, null, ChatRole.ASSISTANT);
            given(messages.findById(fork.getMessageId())).willReturn(Optional.of(fork));

            ChatBranch created = service.createBranch(userId, sessionId, fork.getMessageId());

            assertThat(created.getParentBranchId()).isEqualTo(mainBranchId);
            assertThat(created.getForkMessageId()).isEqualTo(fork.getMessageId());
            assertThat(created.getSessionId()).isEqualTo(sessionId);
            assertThat(created.getBranchId()).isNotNull();
        }

        @Test
        void sessionRowIsLockedBeforeCountingAndCreating() {
            var fork = message(mainBranchId, null, ChatRole.USER);
            given(messages.findById(fork.getMessageId())).willReturn(Optional.of(fork));

            service.createBranch(userId, sessionId, fork.getMessageId());

            InOrder order = inOrder(sessions, branches);
            order.verify(sessions).findByIdForUpdate(sessionId);
            order.verify(branches).countBySessionId(sessionId);
            order.verify(branches).save(any());
        }

        @Test
        void sessionBranchLimitBoundary_49ExistingAllowed_50Rejected() {
            var fork = message(mainBranchId, null, ChatRole.USER);
            given(messages.findById(fork.getMessageId())).willReturn(Optional.of(fork));

            given(branches.countBySessionId(sessionId)).willReturn((long) CounselingLimits.MAX_BRANCHES_PER_SESSION - 1);
            service.createBranch(userId, sessionId, fork.getMessageId());

            given(branches.countBySessionId(sessionId)).willReturn((long) CounselingLimits.MAX_BRANCHES_PER_SESSION);
            assertLimitExceeded(() -> service.createBranch(userId, sessionId, fork.getMessageId()));
            verify(branches, org.mockito.Mockito.times(1)).save(any());
        }

        @Test
        void forkMessageFromAnotherSessionIsForbidden() {
            var foreign = ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(UUID.randomUUID())
                    .branchId(mainBranchId).role(ChatRole.USER).createdAt(LocalDateTime.now()).build();
            given(messages.findById(foreign.getMessageId())).willReturn(Optional.of(foreign));

            assertError(() -> service.createBranch(userId, sessionId, foreign.getMessageId()), ErrorCode.FORBIDDEN);
            verify(branches, never()).save(any());
        }

        @Test
        void unknownForkMessageIsNotFound() {
            UUID missing = UUID.randomUUID();
            given(messages.findById(missing)).willReturn(Optional.empty());

            assertError(() -> service.createBranch(userId, sessionId, missing), ErrorCode.RESOURCE_NOT_FOUND);
            verify(branches, never()).save(any());
        }

        @Test
        void sideThreadMessageCannotBeAForkPoint() {
            var sideMessage = message(mainBranchId, UUID.randomUUID(), ChatRole.USER);
            given(messages.findById(sideMessage.getMessageId())).willReturn(Optional.of(sideMessage));

            assertError(() -> service.createBranch(userId, sessionId, sideMessage.getMessageId()), ErrorCode.INVALID_REQUEST);
            verify(branches, never()).save(any());
        }

        @Test
        void missingSessionAtLockTimeIsNotFound() {
            var fork = message(mainBranchId, null, ChatRole.USER);
            given(messages.findById(fork.getMessageId())).willReturn(Optional.of(fork));
            given(sessions.findByIdForUpdate(sessionId)).willReturn(Optional.empty());

            assertError(() -> service.createBranch(userId, sessionId, fork.getMessageId()), ErrorCode.RESOURCE_NOT_FOUND);
            verify(branches, never()).save(any());
        }
    }

    @Nested
    class RegenerationBranch {

        @Test
        void forksAtUserMessageAndStoresNewReplyAsFirstMessageOfNewBranch() {
            var user = message(mainBranchId, null, ChatRole.USER);
            given(messages.findById(user.getMessageId())).willReturn(Optional.of(user));
            given(chatMessages.sendMessage(eq(userId), eq(sessionId), any(), eq(ChatRole.ASSISTANT), eq("새 답변")))
                    .willAnswer(invocation -> new ChatMessageResult(
                            ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(sessionId)
                                    .branchId(invocation.getArgument(2)).role(ChatRole.ASSISTANT).build(), "새 답변"));

            RegenerationResult result = service.createRegenerationBranch(userId, sessionId, user.getMessageId(), "새 답변");

            assertThat(result.branch().getParentBranchId()).isEqualTo(mainBranchId);
            assertThat(result.branch().getForkMessageId()).isEqualTo(user.getMessageId());
            assertThat(result.assistantMessage().message().getBranchId()).isEqualTo(result.branch().getBranchId());
            assertThat(result.assistantMessage().content()).isEqualTo("새 답변");
        }

        @Test
        void regenerationDoesNotChangeTheActiveBranch() {
            var user = message(mainBranchId, null, ChatRole.USER);
            given(messages.findById(user.getMessageId())).willReturn(Optional.of(user));
            given(chatMessages.sendMessage(any(), any(), any(), any(), any()))
                    .willReturn(new ChatMessageResult(ChatMessage.builder().messageId(UUID.randomUUID())
                            .sessionId(sessionId).branchId(UUID.randomUUID()).role(ChatRole.ASSISTANT).build(), "x"));

            service.createRegenerationBranch(userId, sessionId, user.getMessageId(), "x");

            verify(sessions, never()).save(any());
        }

        @Test
        void forkPointMustBeAUserMessage() {
            var assistant = message(mainBranchId, null, ChatRole.ASSISTANT);
            given(messages.findById(assistant.getMessageId())).willReturn(Optional.of(assistant));

            assertError(() -> service.createRegenerationBranch(userId, sessionId, assistant.getMessageId(), "x"),
                    ErrorCode.INVALID_REQUEST);
            verify(branches, never()).save(any());
            verify(chatMessages, never()).sendMessage(any(), any(), any(), any(), any());
        }

        @Test
        void branchLimitBlocksRegenerationAndNoReplyIsSaved() {
            var user = message(mainBranchId, null, ChatRole.USER);
            given(messages.findById(user.getMessageId())).willReturn(Optional.of(user));
            given(branches.countBySessionId(sessionId)).willReturn((long) CounselingLimits.MAX_BRANCHES_PER_SESSION);

            assertLimitExceeded(() -> service.createRegenerationBranch(userId, sessionId, user.getMessageId(), "x"));
            verify(chatMessages, never()).sendMessage(any(), any(), any(), any(), any());
        }

        @Test
        void sessionLockIsTakenBeforeTheReplyIsSaved() {
            var user = message(mainBranchId, null, ChatRole.USER);
            given(messages.findById(user.getMessageId())).willReturn(Optional.of(user));
            given(chatMessages.sendMessage(any(), any(), any(), any(), any()))
                    .willReturn(new ChatMessageResult(ChatMessage.builder().messageId(UUID.randomUUID())
                            .sessionId(sessionId).branchId(UUID.randomUUID()).role(ChatRole.ASSISTANT).build(), "x"));

            service.createRegenerationBranch(userId, sessionId, user.getMessageId(), "x");

            InOrder order = inOrder(sessions, branches, chatMessages);
            order.verify(sessions).findByIdForUpdate(sessionId);
            order.verify(branches).save(any());
            order.verify(chatMessages).sendMessage(eq(userId), eq(sessionId), any(), eq(ChatRole.ASSISTANT), eq("x"));
        }
    }

    @Nested
    class ListAndActivate {

        @Test
        void listReturnsOnlyBranchesOfThatSession() {
            given(branches.findBySessionId(sessionId)).willReturn(List.of(
                    ChatBranch.builder().branchId(mainBranchId).sessionId(sessionId).createdAt(LocalDateTime.now()).build()));

            assertThat(service.listBranches(userId, sessionId)).hasSize(1);
        }

        @Test
        void activateChangesSessionActiveBranch() {
            UUID branchId = UUID.randomUUID();
            given(getSession.getSession(userId, sessionId)).willReturn(session());
            given(branches.findById(branchId)).willReturn(Optional.of(
                    ChatBranch.builder().branchId(branchId).sessionId(sessionId).createdAt(LocalDateTime.now()).build()));

            service.activateBranch(userId, sessionId, branchId);

            ArgumentCaptor<ChatSession> captor = ArgumentCaptor.forClass(ChatSession.class);
            verify(sessions).save(captor.capture());
            assertThat(captor.getValue().getActiveBranchId()).isEqualTo(branchId);
        }

        @Test
        void activatingBranchFromAnotherSessionIsForbidden() {
            UUID branchId = UUID.randomUUID();
            given(getSession.getSession(userId, sessionId)).willReturn(session());
            given(branches.findById(branchId)).willReturn(Optional.of(
                    ChatBranch.builder().branchId(branchId).sessionId(UUID.randomUUID()).createdAt(LocalDateTime.now()).build()));

            assertError(() -> service.activateBranch(userId, sessionId, branchId), ErrorCode.FORBIDDEN);
            verify(sessions, never()).save(any());
        }

        @Test
        void activatingUnknownBranchIsNotFound() {
            UUID branchId = UUID.randomUUID();
            given(getSession.getSession(userId, sessionId)).willReturn(session());
            given(branches.findById(branchId)).willReturn(Optional.empty());

            assertError(() -> service.activateBranch(userId, sessionId, branchId), ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void activatingBranchOfAnotherUsersSessionIsRejectedByOwnershipCheck() {
            UUID intruder = UUID.randomUUID();
            given(getSession.getSession(intruder, sessionId)).willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            assertError(() -> service.activateBranch(intruder, sessionId, UUID.randomUUID()), ErrorCode.FORBIDDEN);
            verify(sessions, never()).save(any());
        }
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected));
    }

    private static void assertLimitExceeded(Runnable call) {
        assertError(call, ErrorCode.COUNSELING_LIMIT_EXCEEDED);
    }

    private ChatMessage message(UUID branchId, UUID sideThreadId, ChatRole role) {
        return ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(sessionId).branchId(branchId)
                .sideThreadId(sideThreadId).role(role).createdAt(LocalDateTime.now()).build();
    }

    private ChatSession session() {
        return ChatSession.builder().sessionId(sessionId).userId(userId).title("t")
                .activeBranchId(mainBranchId).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
    }
}
