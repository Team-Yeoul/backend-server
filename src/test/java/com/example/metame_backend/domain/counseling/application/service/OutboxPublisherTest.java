package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryBatchUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.OutboxPort;
import com.example.metame_backend.domain.counseling.domain.outbox.MessagePersistedPayload;
import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.BDDMockito.willThrow;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock OutboxPort outbox;
    @Mock MemoryBatchUseCase memoryBatches;

    final LocalDateTime t = LocalDateTime.of(2026, 11, 9, 10, 0);

    private OutboxEvent event(UUID sessionId) {
        UUID messageId = UUID.randomUUID();
        return new OutboxEvent(UUID.randomUUID(), OutboxEvent.MESSAGE_PERSISTED, messageId,
                new MessagePersistedPayload(sessionId, UUID.randomUUID(), null, t).toJson(), t);
    }

    @Test
    void eventsAreAssignedToBatchesInOrderAndMarkedPublished() {
        OutboxEvent first = event(UUID.randomUUID());
        OutboxEvent second = event(UUID.randomUUID());
        given(outbox.findUnpublished(anyInt())).willReturn(List.of(first, second));

        int published = new OutboxPublisher(outbox, memoryBatches).publish();

        assertThat(published).isEqualTo(2);
        InOrder order = inOrder(memoryBatches, outbox);
        order.verify(memoryBatches).assignMessage(any(), any(), any(), org.mockito.ArgumentMatchers.eq(first.aggregateId()), any());
        order.verify(outbox).markPublished(org.mockito.ArgumentMatchers.eq(first.eventId()), any());
        order.verify(memoryBatches).assignMessage(any(), any(), any(), org.mockito.ArgumentMatchers.eq(second.aggregateId()), any());
        order.verify(outbox).markPublished(org.mockito.ArgumentMatchers.eq(second.eventId()), any());
    }

    @Test
    void firstFailureStopsTheRunSoLaterEventsKeepTheirOrder() {
        OutboxEvent first = event(UUID.randomUUID());
        OutboxEvent second = event(UUID.randomUUID());
        given(outbox.findUnpublished(anyInt())).willReturn(List.of(first, second));
        willThrow(new RuntimeException("lock timeout")).given(memoryBatches).assignMessage(any(), any(), any(), any(), any());

        int published = new OutboxPublisher(outbox, memoryBatches).publish();

        assertThat(published).isZero();
        verify(memoryBatches).assignMessage(any(), any(), any(), any(), any());
        verify(outbox, never()).markPublished(any(), any());
    }

    @Test
    void unknownEventTypeIsNotSilentlyDropped() {
        OutboxEvent unknown = new OutboxEvent(UUID.randomUUID(), "SOMETHING_NEW", UUID.randomUUID(), "{}", t);
        given(outbox.findUnpublished(anyInt())).willReturn(List.of(unknown));

        assertThat(new OutboxPublisher(outbox, memoryBatches).publish()).isZero();
        verify(outbox, never()).markPublished(any(), any());
    }

    @Test
    void payloadRoundTripsIncludingASideThread() {
        UUID session = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        UUID thread = UUID.randomUUID();
        var original = new MessagePersistedPayload(session, branch, thread, t);

        assertThat(MessagePersistedPayload.fromJson(original.toJson())).isEqualTo(original);
    }
}
