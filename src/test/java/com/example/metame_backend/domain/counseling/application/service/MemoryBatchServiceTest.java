package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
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

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemoryBatchServiceTest {
    @Mock ChatBatchRepositoryPort batches;
    @Mock ChatSessionRepositoryPort sessions;
    MemoryBatchService service;

    final UUID sessionId = UUID.randomUUID();
    final UUID branchId = UUID.randomUUID();
    final LocalDateTime t0 = LocalDateTime.of(2026, 10, 20, 10, 0);

    @BeforeEach
    void setup() {
        service = new MemoryBatchService(batches, sessions);
        org.mockito.Mockito.lenient().when(sessions.findByIdForUpdate(sessionId)).thenReturn(Optional.of(
                ChatSession.builder().sessionId(sessionId).userId(UUID.randomUUID()).title("t")
                        .createdAt(t0).updatedAt(t0).build()));
        org.mockito.Mockito.lenient().when(batches.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private ChatBatch openBatch(UUID sideThreadId, LocalDateTime lastMessageAt) {
        return ChatBatch.builder().batchId(UUID.randomUUID()).sessionId(sessionId).branchId(branchId)
                .sideThreadId(sideThreadId).status(ChatBatchStatus.OPEN).embeddingState(BatchEmbeddingState.PENDING)
                .createdAt(t0).updatedAt(lastMessageAt).build();
    }

    @Nested
    class Boundary {

        @Test
        void firstMessageOpensANewBatchAndIsSequenceOne() {
            given(batches.findOpenBatch(branchId, null)).willReturn(Optional.empty());

            service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), t0);

            ArgumentCaptor<ChatBatch> created = ArgumentCaptor.forClass(ChatBatch.class);
            verify(batches, org.mockito.Mockito.atLeastOnce()).save(created.capture());
            ChatBatch opened = created.getAllValues().get(0);
            assertThat(opened.getStatus()).isEqualTo(ChatBatchStatus.OPEN);
            assertThat(opened.getEmbeddingState()).isEqualTo(BatchEmbeddingState.PENDING);
            verify(batches).addMessage(eq(opened.getBatchId()), any(), eq(1));
        }

        @Test
        void fullBatchClosesEvenWhenTheGapIsShort() {
            ChatBatch open = openBatch(null, t0);
            given(batches.findOpenBatch(branchId, null)).willReturn(Optional.of(open));
            given(batches.countMessages(open.getBatchId())).willReturn((long) MemoryBatchService.MAX_MESSAGES_PER_BATCH);

            service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), t0.plusMinutes(1));

            verify(batches).save(argThat(b -> b.getBatchId().equals(open.getBatchId())
                    && b.getStatus() == ChatBatchStatus.CLOSED));
            verify(batches).addMessage(argThat(id -> !id.equals(open.getBatchId())), any(), eq(1));
        }

        @Test
        void messageWithinGapJoinsTheSameBatchWithNextSequence() {
            ChatBatch open = openBatch(null, t0);
            given(batches.findOpenBatch(branchId, null)).willReturn(Optional.of(open));
            given(batches.countMessages(open.getBatchId())).willReturn(2L);

            service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), t0.plusMinutes(5));

            verify(batches).addMessage(eq(open.getBatchId()), any(), eq(3));
            verify(batches, never()).save(org.mockito.ArgumentMatchers.argThat(b -> b.getStatus() == ChatBatchStatus.CLOSED));
        }

        @Test
        void gapOfExactlyThirtyMinutesStaysInTheSameBatch() {
            ChatBatch open = openBatch(null, t0);
            given(batches.findOpenBatch(branchId, null)).willReturn(Optional.of(open));
            given(batches.countMessages(open.getBatchId())).willReturn(0L);

            service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), t0.plusMinutes(30));

            verify(batches).addMessage(eq(open.getBatchId()), any(), eq(1));
        }

        @Test
        void gapOverThirtyMinutesClosesOldBatchAndOpensANewOne() {
            ChatBatch open = openBatch(null, t0);
            given(batches.findOpenBatch(branchId, null)).willReturn(Optional.of(open));
            LocalDateTime later = t0.plusMinutes(30).plusSeconds(1);

            service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), later);

            ArgumentCaptor<ChatBatch> saved = ArgumentCaptor.forClass(ChatBatch.class);
            verify(batches, org.mockito.Mockito.atLeastOnce()).save(saved.capture());
            assertThat(saved.getAllValues()).anySatisfy(b -> {
                assertThat(b.getBatchId()).isEqualTo(open.getBatchId());
                assertThat(b.getStatus()).isEqualTo(ChatBatchStatus.CLOSED);
            });
            verify(batches, never()).countMessages(open.getBatchId());
            ArgumentCaptor<UUID> newBatch = ArgumentCaptor.forClass(UUID.class);
            verify(batches).addMessage(newBatch.capture(), any(), eq(1));
            assertThat(newBatch.getValue()).isNotEqualTo(open.getBatchId());
        }

        @Test
        void gapHelperBoundary() {
            assertThat(MemoryBatchService.gapExceeded(t0, t0.plus(MemoryBatchService.BATCH_TIME_GAP))).isFalse();
            assertThat(MemoryBatchService.gapExceeded(t0, t0.plus(MemoryBatchService.BATCH_TIME_GAP).plusNanos(1))).isTrue();
            assertThat(Duration.ofMinutes(30)).isEqualTo(MemoryBatchService.BATCH_TIME_GAP);
        }
    }

    @Nested
    class Streams {

        @Test
        void sideThreadMessagesUseTheThreadStreamNotTheMainStream() {
            UUID thread = UUID.randomUUID();
            given(batches.findOpenBatch(branchId, thread)).willReturn(Optional.empty());

            service.assignMessage(sessionId, branchId, thread, UUID.randomUUID(), t0);

            ArgumentCaptor<ChatBatch> created = ArgumentCaptor.forClass(ChatBatch.class);
            verify(batches, org.mockito.Mockito.atLeastOnce()).save(created.capture());
            assertThat(created.getAllValues()).allSatisfy(b -> assertThat(b.getSideThreadId()).isEqualTo(thread));
            verify(batches, never()).findOpenBatch(branchId, null);
        }

        @Test
        void mainStreamLookupIgnoresSideThreadBatches() {
            given(batches.findOpenBatch(branchId, null)).willReturn(Optional.empty());

            service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), t0);

            verify(batches).findOpenBatch(branchId, null);
        }

        @Test
        void sideThreadGapIsEvaluatedIndependentlyOfMainStream() {
            UUID thread = UUID.randomUUID();
            ChatBatch threadBatch = openBatch(thread, t0);
            given(batches.findOpenBatch(branchId, thread)).willReturn(Optional.of(threadBatch));
            given(batches.countMessages(threadBatch.getBatchId())).willReturn(4L);

            service.assignMessage(sessionId, branchId, thread, UUID.randomUUID(), t0.plusMinutes(1));

            verify(batches).addMessage(eq(threadBatch.getBatchId()), any(), eq(5));
        }
    }

    @Nested
    class Concurrency {

        @Test
        void sessionRowIsLockedBeforeReadingOrWritingBatches() {
            given(batches.findOpenBatch(branchId, null)).willReturn(Optional.empty());

            service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), t0);

            InOrder order = inOrder(sessions, batches);
            order.verify(sessions).findByIdForUpdate(sessionId);
            order.verify(batches).findOpenBatch(branchId, null);
        }

        @Test
        void missingSessionWritesNothing() {
            given(sessions.findByIdForUpdate(sessionId)).willReturn(Optional.empty());

            assertThatThrownBy(() -> service.assignMessage(sessionId, branchId, null, UUID.randomUUID(), t0))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
            verify(batches, never()).save(any());
            verify(batches, never()).addMessage(any(), any(), org.mockito.ArgumentMatchers.anyInt());
        }
    }

    @Nested
    class Idempotency {

        @Test
        void duplicateDeliveryOfAnAssignedMessageIsIgnored() {
            UUID messageId = UUID.randomUUID();
            given(batches.isMessageAssigned(messageId)).willReturn(true);

            service.assignMessage(sessionId, branchId, null, messageId, t0);

            verify(batches, never()).findOpenBatch(any(), any());
            verify(batches, never()).addMessage(any(), any(), org.mockito.ArgumentMatchers.anyInt());
            verify(batches, never()).save(any());
        }
    }

    @Nested
    class IdleClose {

        final LocalDateTime now = t0.plusHours(3);

        @Test
        void staleOpenBatchIsClosedUsingTheSameGapAsAssignment() {
            ChatBatch stale = openBatch(null, now.minusMinutes(31));
            given(batches.findIdleOpenBatches(now.minusMinutes(30))).willReturn(java.util.List.of(stale));
            given(batches.findByIdForUpdate(stale.getBatchId())).willReturn(Optional.of(stale));

            int closed = service.closeIdleBatches(now);

            assertThat(closed).isEqualTo(1);
            ArgumentCaptor<ChatBatch> saved = ArgumentCaptor.forClass(ChatBatch.class);
            verify(batches).save(saved.capture());
            assertThat(saved.getValue().getStatus()).isEqualTo(ChatBatchStatus.CLOSED);
            assertThat(saved.getValue().getBatchId()).isEqualTo(stale.getBatchId());
        }

        @Test
        void batchThatGotActivityBeforeTheLockIsLeftOpen() {
            ChatBatch stale = openBatch(null, now.minusMinutes(31));
            ChatBatch freshlyTouched = openBatch(null, now.minusMinutes(2));
            freshlyTouched = freshlyTouched.toBuilder().batchId(stale.getBatchId()).build();
            given(batches.findIdleOpenBatches(now.minusMinutes(30))).willReturn(java.util.List.of(stale));
            given(batches.findByIdForUpdate(stale.getBatchId())).willReturn(Optional.of(freshlyTouched));

            assertThat(service.closeIdleBatches(now)).isZero();
            verify(batches, never()).save(any());
        }

        @Test
        void thirtyMinutesExactlyIsStillTheSameBatch() {
            ChatBatch edge = openBatch(null, now.minusMinutes(30));
            given(batches.findIdleOpenBatches(now.minusMinutes(30))).willReturn(java.util.List.of(edge));
            given(batches.findByIdForUpdate(edge.getBatchId())).willReturn(Optional.of(edge));

            assertThat(service.closeIdleBatches(now)).isZero();
            verify(batches, never()).save(any());
        }

        @Test
        void secondRunFindsNothingToCloseSoItIsIdempotent() {
            ChatBatch stale = openBatch(null, now.minusMinutes(31));
            given(batches.findIdleOpenBatches(now.minusMinutes(30)))
                    .willReturn(java.util.List.of(stale))
                    .willReturn(java.util.List.of());
            given(batches.findByIdForUpdate(stale.getBatchId())).willReturn(Optional.of(stale));

            assertThat(service.closeIdleBatches(now)).isEqualTo(1);
            assertThat(service.closeIdleBatches(now)).isZero();
            verify(batches, org.mockito.Mockito.times(1)).save(any());
        }
    }
}
