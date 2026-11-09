package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.OutboxPort;
import com.example.metame_backend.domain.counseling.domain.outbox.MessagePersistedPayload;
import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;
import org.mockito.ArgumentCaptor;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.*;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatMessageServiceTest {
    @Mock ChatMessageRepositoryPort messages;
    @Mock ChatBranchRepositoryPort branches;
    @Mock GetChatSessionUseCase sessions;
    @Mock OutboxPort outbox;
    ChatMessageService service;

    final UUID userId = UUID.randomUUID();
    final UUID sessionId = UUID.randomUUID();
    final UUID mainBranchId = UUID.randomUUID();
    final Map<UUID, MessageRevision> revisionsById = new HashMap<>();

    @BeforeEach
    void setup() {
        service = new ChatMessageService(messages, branches, sessions, outbox);
        lenient().when(messages.findRevisionsByIds(anyCollection())).thenAnswer(inv -> revisionsFor(inv.getArgument(0)));
        lenient().when(messages.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(messages.findGenerationsByIds(anyCollection())).thenReturn(List.of());
    }

    // ---------- 기존 시나리오 ----------

    @Nested
    class Revise {

        @Test
        void revisionBecomesActiveAndKeepsTheOriginal() {
            ChatMessage message = stored(mainBranchId, null, ChatRole.USER, "before");
            ownedBranch(mainBranchId, null, null);
            given(messages.findById(message.getMessageId())).willReturn(Optional.of(message));
            given(messages.findRevisionsByMessageId(message.getMessageId())).willReturn(List.of(revisionOf(message, 1, "before")));

            ChatMessageResult revised = service.reviseMessage(userId, sessionId, message.getMessageId(), "after");

            assertThat(revised.content()).isEqualTo("after");
            verify(messages).saveRevision(org.mockito.ArgumentMatchers.argThat(r -> r.getRevisionNo() == 2
                    && r.getContent().equals("after")));
            assertThat(revised.message().getActiveRevisionId()).isNotEqualTo(message.getActiveRevisionId());
            assertThat(revised.message().getSelectedGenerationId()).isNull();
        }

        @Test
        void cannotReviseMessageFromAnotherSession() {
            ChatMessage foreign = ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(UUID.randomUUID())
                    .branchId(mainBranchId).role(ChatRole.USER).activeRevisionId(UUID.randomUUID())
                    .createdAt(LocalDateTime.now()).build();
            given(messages.findById(foreign.getMessageId())).willReturn(Optional.of(foreign));

            assertError(() -> service.reviseMessage(userId, sessionId, foreign.getMessageId(), "x"), ErrorCode.FORBIDDEN);
            verify(messages, never()).saveRevision(any());
        }

        @Test
        void revisionOfAnotherMessageIsNotReturned() {
            ChatMessage message = stored(mainBranchId, null, ChatRole.USER, "a");
            ownedBranch(mainBranchId, null, null);
            MessageRevision foreignRevision = MessageRevision.builder().revisionId(message.getActiveRevisionId())
                    .messageId(UUID.randomUUID()).revisionNo(1).content("x").build();
            revisionsById.put(foreignRevision.getRevisionId(), foreignRevision);
            given(messages.findByBranchId(mainBranchId)).willReturn(List.of(message));

            assertError(() -> service.listBranchMessages(userId, sessionId, mainBranchId), ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void reviseRejectsBlankAndOverlongContentBeforeAnyWrite() {
            assertError(() -> service.reviseMessage(userId, sessionId, UUID.randomUUID(), "   "), ErrorCode.INVALID_REQUEST);
            assertError(() -> service.reviseMessage(userId, sessionId, UUID.randomUUID(),
                    "가".repeat(CounselingLimits.MAX_CONTENT_LENGTH + 1)), ErrorCode.INVALID_REQUEST);
            verify(messages, never()).saveRevision(any());
        }

        @Test
        void reviseAcceptsExactlyTheMaximumLength() {
            ChatMessage message = stored(mainBranchId, null, ChatRole.USER, "a");
            ownedBranch(mainBranchId, null, null);
            given(messages.findById(message.getMessageId())).willReturn(Optional.of(message));
            given(messages.findRevisionsByMessageId(message.getMessageId())).willReturn(List.of(revisionOf(message, 1, "a")));

            ChatMessageResult revised = service.reviseMessage(userId, sessionId, message.getMessageId(),
                    "가".repeat(CounselingLimits.MAX_CONTENT_LENGTH));

            assertThat(revised.content()).hasSize(CounselingLimits.MAX_CONTENT_LENGTH);
        }
    }

    // ---------- 메시지 저장 경계 ----------

    @Nested
    class SendMessage {

        @Test
        void contentBoundary_4000Accepted_4001Rejected_blankRejected_nullRejected() {
            ownedBranch(mainBranchId, null, null);

            service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER, "가".repeat(CounselingLimits.MAX_CONTENT_LENGTH));
            assertError(() -> service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER,
                    "가".repeat(CounselingLimits.MAX_CONTENT_LENGTH + 1)), ErrorCode.INVALID_REQUEST);
            assertError(() -> service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER, " \n "), ErrorCode.INVALID_REQUEST);
            assertError(() -> service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER, null), ErrorCode.INVALID_REQUEST);
        }

        @Test
        void rejectedContentIsNeverWritten() {
            ownedBranch(mainBranchId, null, null);

            assertError(() -> service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER, ""), ErrorCode.INVALID_REQUEST);
            verify(messages, never()).save(any());
            verify(messages, never()).saveRevision(any());
        }

        @Test
        void sendToBranchOfAnotherSessionIsForbidden() {
            UUID foreignSession = UUID.randomUUID();
            given(branches.findById(mainBranchId)).willReturn(Optional.of(
                    ChatBranch.builder().branchId(mainBranchId).sessionId(foreignSession).createdAt(LocalDateTime.now()).build()));

            assertError(() -> service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER, "hi"), ErrorCode.FORBIDDEN);
            verify(messages, never()).save(any());
        }

        @Test
        void everyPersistedMessageIsAssignedToItsStreamBatch() {
            ownedBranch(mainBranchId, null, null);

            ChatMessageResult saved = service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER, "hi");

            MessagePersistedPayload payload = capturedPayload(saved.message().getMessageId());
            assertThat(payload.sessionId()).isEqualTo(sessionId);
            assertThat(payload.branchId()).isEqualTo(mainBranchId);
            assertThat(payload.sideThreadId()).isNull();
            assertThat(payload.createdAt()).isEqualTo(saved.message().getCreatedAt());
        }

        @Test
        void sideThreadMessageIsAssignedToTheThreadStream() {
            ownedBranch(mainBranchId, null, null);
            UUID thread = UUID.randomUUID();

            ChatMessageResult saved = service.saveToThread(userId, sessionId, mainBranchId, thread, ChatRole.USER, "t");

            assertThat(capturedPayload(saved.message().getMessageId()).sideThreadId()).isEqualTo(thread);
        }

        @Test
        void rejectedContentIsNotBatched() {
            ownedBranch(mainBranchId, null, null);

            assertError(() -> service.sendMessage(userId, sessionId, mainBranchId, ChatRole.USER, " "), ErrorCode.INVALID_REQUEST);
            verify(outbox, never()).append(any());
        }

        @Test
        void saveToThreadStoresSideThreadIdAndValidatesContent() {
            ownedBranch(mainBranchId, null, null);
            UUID threadId = UUID.randomUUID();

            ChatMessageResult saved = service.saveToThread(userId, sessionId, mainBranchId, threadId, ChatRole.ASSISTANT, "답");

            assertThat(saved.message().getSideThreadId()).isEqualTo(threadId);
            assertError(() -> service.saveToThread(userId, sessionId, mainBranchId, threadId, ChatRole.USER, " "),
                    ErrorCode.INVALID_REQUEST);
        }
    }

    // ---------- 브랜치 경로 ----------

    @Nested
    class BranchPath {

        @Test
        void childBranchSeesParentOnlyUpToForkPointPlusItsOwnMessages() {
            ChatMessage p1 = stored(mainBranchId, null, ChatRole.USER, "p1");
            ChatMessage p2 = stored(mainBranchId, null, ChatRole.ASSISTANT, "p2");
            ChatMessage p3 = stored(mainBranchId, null, ChatRole.USER, "p3 fork");
            ChatMessage p4 = stored(mainBranchId, null, ChatRole.ASSISTANT, "p4 after fork, must be hidden");
            UUID childId = UUID.randomUUID();
            ownedBranch(childId, mainBranchId, p3.getMessageId());
            ownedBranch(mainBranchId, null, null);
            givenBranchMessages(mainBranchId, List.of(p1, p2, p3, p4));
            ChatMessage c1 = stored(childId, null, ChatRole.ASSISTANT, "child reply");
            givenBranchMessages(childId, List.of(c1));

            List<ChatMessageResult> history = service.listBranchMessages(userId, sessionId, childId);

            assertThat(history).extracting(ChatMessageResult::content)
                    .containsExactly("p1", "p2", "p3 fork", "child reply");
        }

        @Test
        void grandchildInheritsTheWholeChainUpToEachForkPoint() {
            ChatMessage a1 = stored(mainBranchId, null, ChatRole.USER, "a1");
            ChatMessage a2 = stored(mainBranchId, null, ChatRole.ASSISTANT, "a2 fork");
            ChatMessage a3 = stored(mainBranchId, null, ChatRole.USER, "a3 hidden");
            UUID child = UUID.randomUUID();
            UUID grandchild = UUID.randomUUID();
            ownedBranch(mainBranchId, null, null);
            ownedBranch(child, mainBranchId, a2.getMessageId());
            ownedBranch(grandchild, child, null); // 아래에서 fork를 child의 메시지로 교체
            givenBranchMessages(mainBranchId, List.of(a1, a2, a3));
            ChatMessage b1 = stored(child, null, ChatRole.USER, "b1 fork");
            givenBranchMessages(child, List.of(b1));
            // grandchild는 child의 b1에서 분기
            ownedBranch(grandchild, child, b1.getMessageId());
            ChatMessage g1 = stored(grandchild, null, ChatRole.ASSISTANT, "g1");
            givenBranchMessages(grandchild, List.of(g1));

            List<ChatMessageResult> history = service.listBranchMessages(userId, sessionId, grandchild);

            assertThat(history).extracting(ChatMessageResult::content)
                    .containsExactly("a1", "a2 fork", "b1 fork", "g1");
        }

        @Test
        void sideThreadMessagesNeverAppearInBranchPathEitherLevel() {
            UUID thread = UUID.randomUUID();
            ChatMessage p1 = stored(mainBranchId, null, ChatRole.USER, "p1");
            ChatMessage pSide = stored(mainBranchId, thread, ChatRole.ASSISTANT, "side in parent");
            UUID child = UUID.randomUUID();
            ownedBranch(mainBranchId, null, null);
            ownedBranch(child, mainBranchId, p1.getMessageId());
            givenBranchMessages(mainBranchId, List.of(p1, pSide));
            givenBranchMessages(child, List.of(stored(child, thread, ChatRole.USER, "side in child")));

            assertThat(service.listBranchMessages(userId, sessionId, child)).extracting(ChatMessageResult::content)
                    .containsExactly("p1");
        }

        @Test
        void forkPointMissingFromParentPathIsNotFound() {
            UUID child = UUID.randomUUID();
            ownedBranch(mainBranchId, null, null);
            ownedBranch(child, mainBranchId, UUID.randomUUID());
            givenBranchMessages(mainBranchId, List.of(stored(mainBranchId, null, ChatRole.USER, "p1")));
            givenBranchMessages(child, List.of());

            assertError(() -> service.listBranchMessages(userId, sessionId, child), ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void emptyBranchReturnsEmptyHistory() {
            ownedBranch(mainBranchId, null, null);
            givenBranchMessages(mainBranchId, List.of());

            assertThat(service.listBranchMessages(userId, sessionId, mainBranchId)).isEmpty();
        }

        @Test
        void sameBranchPathIsStableAcrossCalls() {
            ChatMessage p1 = stored(mainBranchId, null, ChatRole.USER, "p1");
            ownedBranch(mainBranchId, null, null);
            givenBranchMessages(mainBranchId, List.of(p1));

            var first = service.listBranchMessages(userId, sessionId, mainBranchId);
            var second = service.listBranchMessages(userId, sessionId, mainBranchId);

            assertThat(first).extracting(ChatMessageResult::content).isEqualTo(second.stream().map(ChatMessageResult::content).toList());
        }

        @Test
        void messageWithoutRevisionInTheBranchIsNotFound() {
            ChatMessage orphan = ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(sessionId).branchId(mainBranchId)
                    .role(ChatRole.USER).activeRevisionId(UUID.randomUUID()).createdAt(LocalDateTime.now()).build();
            ownedBranch(mainBranchId, null, null);
            givenBranchMessages(mainBranchId, List.of(orphan));

            assertError(() -> service.listBranchMessages(userId, sessionId, mainBranchId), ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void branchOfAnotherSessionIsForbiddenForListing() {
            UUID otherSession = UUID.randomUUID();
            given(branches.findById(mainBranchId)).willReturn(Optional.of(
                    ChatBranch.builder().branchId(mainBranchId).sessionId(otherSession).createdAt(LocalDateTime.now()).build()));

            assertError(() -> service.listBranchMessages(userId, sessionId, mainBranchId), ErrorCode.FORBIDDEN);
        }
    }

    // ---------- 문맥 / 사이드 스레드 조회 ----------

    @Nested
    class ContextAndThreads {

        @Test
        void contextStopsAtAnchorInclusive() {
            ChatMessage m1 = stored(mainBranchId, null, ChatRole.USER, "m1");
            ChatMessage m2 = stored(mainBranchId, null, ChatRole.ASSISTANT, "m2 anchor");
            ChatMessage m3 = stored(mainBranchId, null, ChatRole.USER, "m3");
            ownedBranch(mainBranchId, null, null);
            givenBranchMessages(mainBranchId, List.of(m1, m2, m3));

            var context = service.listContextUntil(userId, sessionId, mainBranchId, m2.getMessageId());

            assertThat(context).extracting(ChatMessageResult::content).containsExactly("m1", "m2 anchor");
        }

        @Test
        void anchorAtFirstMessageGivesSingleItemContext() {
            ChatMessage m1 = stored(mainBranchId, null, ChatRole.USER, "m1");
            ownedBranch(mainBranchId, null, null);
            givenBranchMessages(mainBranchId, List.of(m1));

            assertThat(service.listContextUntil(userId, sessionId, mainBranchId, m1.getMessageId()))
                    .extracting(ChatMessageResult::content).containsExactly("m1");
        }

        @Test
        void anchorAfterForkPointIsNotInChildContext() {
            ChatMessage p1 = stored(mainBranchId, null, ChatRole.USER, "p1 fork");
            ChatMessage p2 = stored(mainBranchId, null, ChatRole.ASSISTANT, "p2 only in parent");
            UUID child = UUID.randomUUID();
            ownedBranch(mainBranchId, null, null);
            ownedBranch(child, mainBranchId, p1.getMessageId());
            givenBranchMessages(mainBranchId, List.of(p1, p2));
            givenBranchMessages(child, List.of());

            assertError(() -> service.listContextUntil(userId, sessionId, child, p2.getMessageId()),
                    ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void anchorThatIsASideThreadMessageIsNotInBranchContext() {
            UUID thread = UUID.randomUUID();
            ChatMessage side = stored(mainBranchId, thread, ChatRole.USER, "side");
            ownedBranch(mainBranchId, null, null);
            givenBranchMessages(mainBranchId, List.of());

            assertError(() -> service.listContextUntil(userId, sessionId, mainBranchId, side.getMessageId()),
                    ErrorCode.RESOURCE_NOT_FOUND);
        }

        @Test
        void threadListingOnlyReturnsThatThreadInOrder() {
            UUID thread = UUID.randomUUID();
            UUID otherThread = UUID.randomUUID();
            ChatMessage t1 = stored(mainBranchId, thread, ChatRole.USER, "t1");
            ChatMessage t2 = stored(mainBranchId, thread, ChatRole.ASSISTANT, "t2");
            given(messages.findBySideThreadId(thread)).willReturn(List.of(t1, t2));

            assertThat(service.listThreadMessages(userId, sessionId, thread)).extracting(ChatMessageResult::content)
                    .containsExactly("t1", "t2");
            verify(messages, never()).findBySideThreadId(otherThread);
        }

        @Test
        void threadOfAnotherSessionIsForbidden() {
            UUID thread = UUID.randomUUID();
            ChatMessage foreign = ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(UUID.randomUUID())
                    .branchId(mainBranchId).sideThreadId(thread).role(ChatRole.USER).activeRevisionId(UUID.randomUUID())
                    .createdAt(LocalDateTime.now()).build();
            given(messages.findBySideThreadId(thread)).willReturn(List.of(foreign));

            assertError(() -> service.listThreadMessages(userId, sessionId, thread), ErrorCode.FORBIDDEN);
        }
    }

    // ---------- helpers ----------

    @Test
    void singleMessageIsReturnedWithItsActiveContent() {
        ownedBranch(mainBranchId, null, null);
        ChatMessage stored = stored(mainBranchId, null, ChatRole.ASSISTANT, "답변 내용");
        given(messages.findById(stored.getMessageId())).willReturn(Optional.of(stored));

        var result = service.getMessage(userId, sessionId, stored.getMessageId());

        assertThat(result.message().getMessageId()).isEqualTo(stored.getMessageId());
        assertThat(result.content()).isEqualTo("답변 내용");
    }

    @Test
    void messageOfAnotherSessionOrUnknownIdLooksNotFound() {
        ChatMessage otherSession = ChatMessage.builder().messageId(UUID.randomUUID()).sessionId(UUID.randomUUID())
                .branchId(mainBranchId).role(ChatRole.USER).createdAt(LocalDateTime.now()).build();
        given(messages.findById(otherSession.getMessageId())).willReturn(Optional.of(otherSession));
        UUID unknown = UUID.randomUUID();
        given(messages.findById(unknown)).willReturn(Optional.empty());

        assertError(() -> service.getMessage(userId, sessionId, otherSession.getMessageId()), ErrorCode.RESOURCE_NOT_FOUND);
        assertError(() -> service.getMessage(userId, sessionId, unknown), ErrorCode.RESOURCE_NOT_FOUND);
    }

    private MessagePersistedPayload capturedPayload(UUID messageId) {
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).append(captor.capture());
        assertThat(captor.getValue().eventType()).isEqualTo(OutboxEvent.MESSAGE_PERSISTED);
        assertThat(captor.getValue().aggregateId()).isEqualTo(messageId);
        return MessagePersistedPayload.fromJson(captor.getValue().payload());
    }

    private void ownedBranch(UUID branchId, UUID parentId, UUID forkId) {
        lenient().when(branches.findById(branchId)).thenReturn(Optional.of(ChatBranch.builder()
                .branchId(branchId).sessionId(sessionId).parentBranchId(parentId).forkMessageId(forkId)
                .createdAt(LocalDateTime.now()).build()));
    }

    private void givenBranchMessages(UUID branchId, List<ChatMessage> list) {
        lenient().when(messages.findByBranchId(branchId)).thenReturn(list);
    }

    /** 저장된 메시지와 그 활성 revision을 만든다. */
    private ChatMessage stored(UUID branchId, UUID sideThreadId, ChatRole role, String content) {
        UUID messageId = UUID.randomUUID();
        UUID revisionId = UUID.randomUUID();
        ChatMessage message = ChatMessage.builder().messageId(messageId).sessionId(sessionId).branchId(branchId)
                .sideThreadId(sideThreadId).role(role).activeRevisionId(revisionId).createdAt(LocalDateTime.now()).build();
        revisionsById.put(revisionId, MessageRevision.builder().revisionId(revisionId).messageId(messageId)
                .revisionNo(1).content(content).createdAt(LocalDateTime.now()).build());
        return message;
    }

    private MessageRevision revisionOf(ChatMessage message, int no, String content) {
        return MessageRevision.builder().revisionId(message.getActiveRevisionId()).messageId(message.getMessageId())
                .revisionNo(no).content(content).createdAt(LocalDateTime.now()).build();
    }

    private List<MessageRevision> revisionsFor(Collection<UUID> ids) {
        List<MessageRevision> found = new ArrayList<>();
        for (UUID id : ids) {
            MessageRevision revision = revisionsById.get(id);
            if (revision != null) {
                found.add(revision);
            }
        }
        return found;
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected));
    }
}
