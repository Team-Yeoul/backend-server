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
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock MemoryBatchUseCase memoryBatches;

    final LocalDateTime t = LocalDateTime.of(2026, 11, 9, 10, 0);
    final InMemoryOutbox outbox = new InMemoryOutbox();

    OutboxPublisher publisher() {
        // 테스트에서는 트랜잭션 경계를 흉내만 낸다. 실제 잠금은 DB 통합 테스트 영역이다.
        return new OutboxPublisher(outbox, memoryBatches, mock(PlatformTransactionManager.class));
    }

    private OutboxEvent event(UUID sessionId) {
        UUID messageId = UUID.randomUUID();
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), OutboxEvent.MESSAGE_PERSISTED, messageId,
                new MessagePersistedPayload(sessionId, UUID.randomUUID(), null, t).toJson(), t);
        outbox.append(event);
        return event;
    }

    @Test
    void eventsAreAssignedToBatchesInOrderAndMarkedPublished() {
        OutboxEvent first = event(UUID.randomUUID());
        OutboxEvent second = event(UUID.randomUUID());

        int published = publisher().publish();

        assertThat(published).isEqualTo(2);
        InOrder order = inOrder(memoryBatches);
        order.verify(memoryBatches).assignMessage(any(), any(), any(), eq(first.aggregateId()), any());
        order.verify(memoryBatches).assignMessage(any(), any(), any(), eq(second.aggregateId()), any());
        assertThat(outbox.row(first.eventId()).publishedAt).isNotNull();
        assertThat(outbox.row(second.eventId()).publishedAt).isNotNull();
    }

    @Test
    void retryableFailureStopsTheRunSoLaterEventsKeepTheirOrder() {
        OutboxEvent first = event(UUID.randomUUID());
        OutboxEvent second = event(UUID.randomUUID());
        willThrow(new RuntimeException("lock timeout")).given(memoryBatches)
                .assignMessage(any(), any(), any(), eq(first.aggregateId()), any());

        int published = publisher().publish();

        assertThat(published).isZero();
        verify(memoryBatches, never()).assignMessage(any(), any(), any(), eq(second.aggregateId()), any());
        assertThat(outbox.row(first.eventId()).attempts).isEqualTo(1);
        assertThat(outbox.row(first.eventId()).publishedAt).isNull();
        assertThat(outbox.row(second.eventId()).publishedAt).isNull();
    }

    @Test
    void permanentlyFailingEventIsRetriedThenMarkedDeadAndLaterEventsStillProcess() {
        // 세션이 삭제된 경우처럼 계속 실패하는 이벤트가 맨 앞에 있다
        OutboxEvent broken = event(UUID.randomUUID());
        OutboxEvent healthy = event(UUID.randomUUID());
        willThrow(new IllegalStateException("session gone")).given(memoryBatches)
                .assignMessage(any(), any(), any(), eq(broken.aggregateId()), any());
        OutboxPublisher publisher = publisher();

        // 한도 전까지는 실행마다 한 번씩 재시도하고, 뒤 이벤트는 기다린다
        for (int run = 1; run < OutboxPublisher.MAX_ATTEMPTS; run++) {
            assertThat(publisher.publish()).isZero();
            assertThat(outbox.row(broken.eventId()).attempts).isEqualTo(run);
            assertThat(outbox.row(broken.eventId()).failedAt).isNull();
        }

        // 한도에 닿는 실행에서 실패 확정으로 표시하고, 뒤의 정상 이벤트를 처리한다
        assertThat(publisher.publish()).isEqualTo(1);
        InMemoryOutbox.Row brokenRow = outbox.row(broken.eventId());
        assertThat(brokenRow.failedAt).isNotNull();
        assertThat(brokenRow.publishedAt).isNull();
        assertThat(brokenRow.lastError).isEqualTo("IllegalStateException");
        assertThat(outbox.row(healthy.eventId()).publishedAt).isNotNull();

        // 실패 확정된 이벤트는 다시 시도하지 않는다
        publisher.publish();
        verify(memoryBatches, org.mockito.Mockito.times(OutboxPublisher.MAX_ATTEMPTS))
                .assignMessage(any(), any(), any(), eq(broken.aggregateId()), any());
    }

    @Test
    void unknownEventTypeIsNotSilentlyDropped() {
        OutboxEvent unknown = new OutboxEvent(UUID.randomUUID(), "SOMETHING_NEW", UUID.randomUUID(), "{}", t);
        outbox.append(unknown);

        assertThat(publisher().publish()).isZero();
        assertThat(outbox.row(unknown.eventId()).publishedAt).isNull();
        assertThat(outbox.row(unknown.eventId()).attempts).isEqualTo(1);
    }

    @Test
    void payloadRoundTripsIncludingASideThread() {
        UUID session = UUID.randomUUID();
        UUID branch = UUID.randomUUID();
        UUID thread = UUID.randomUUID();
        var original = new MessagePersistedPayload(session, branch, thread, t);

        assertThat(MessagePersistedPayload.fromJson(original.toJson())).isEqualTo(original);
    }

    /** 재시도 횟수와 실패 확정을 흉내 내는 아웃박스. 발생 순서대로 처리 대상을 돌려준다. */
    static final class InMemoryOutbox implements OutboxPort {

        static final class Row {
            final OutboxEvent event;
            LocalDateTime publishedAt;
            int attempts;
            String lastError;
            LocalDateTime failedAt;

            Row(OutboxEvent event) {
                this.event = event;
            }
        }

        private final Map<UUID, Row> rows = new LinkedHashMap<>();

        Row row(UUID eventId) {
            return rows.get(eventId);
        }

        @Override
        public void append(OutboxEvent event) {
            rows.put(event.eventId(), new Row(event));
        }

        @Override
        public List<OutboxEvent> lockUnpublished(int limit) {
            List<OutboxEvent> pending = new ArrayList<>();
            for (Row row : rows.values()) {
                if (row.publishedAt == null && row.failedAt == null && pending.size() < limit) {
                    pending.add(row.event);
                }
            }
            return pending;
        }

        @Override
        public void markPublished(UUID eventId, LocalDateTime publishedAt) {
            rows.get(eventId).publishedAt = publishedAt;
        }

        @Override
        public boolean recordFailure(UUID eventId, String lastError, int maxAttempts, LocalDateTime failedAt) {
            Row row = rows.get(eventId);
            row.attempts++;
            row.lastError = lastError;
            if (row.attempts >= maxAttempts) {
                row.failedAt = failedAt;
                return true;
            }
            return false;
        }
    }
}
