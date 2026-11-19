package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.OutboxPort;
import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;
import com.example.metame_backend.domain.counseling.infrastructure.entity.OutboxEventEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import com.example.metame_backend.domain.counseling.domain.outbox.MessagePersistedPayload;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class OutboxRepositoryAdapter implements OutboxPort {

    private final OutboxEventJpa events;

    @Override
    public void append(OutboxEvent event) {
        events.save(OutboxEventEntity.builder()
                .eventId(event.eventId()).eventType(event.eventType()).aggregateId(event.aggregateId())
                .payload(event.payload()).createdAt(event.createdAt())
                .streamKey(streamKeyOf(event)).build());
    }

    /**
     * 순서를 지킬 스트림 키. 메시지 이벤트는 세션·브랜치·사이드 스레드 단위로 나눈다.
     * 페이로드를 읽을 수 없으면 집합체 단위로 나눈다(순서 보장은 같은 집합체 안에서만).
     */
    static String streamKeyOf(OutboxEvent event) {
        if (OutboxEvent.MESSAGE_PERSISTED.equals(event.eventType())) {
            try {
                var payload = MessagePersistedPayload.fromJson(event.payload());
                return payload.sessionId() + ":" + payload.branchId() + ":"
                        + (payload.sideThreadId() == null ? "-" : payload.sideThreadId());
            } catch (RuntimeException e) {
                // 아래 기본 키로 떨어진다
            }
        }
        return event.eventType() + ":" + event.aggregateId();
    }

    @Override
    public List<OutboxEvent> lockUnpublished(int limit) {
        return events.lockUnpublishedInOrder(PageRequest.of(0, limit)).stream()
                .map(e -> new OutboxEvent(e.getEventId(), e.getEventType(), e.getAggregateId(), e.getPayload(),
                        e.getCreatedAt()))
                .toList();
    }

    @Override
    public void markPublished(UUID eventId, LocalDateTime publishedAt) {
        events.findById(eventId).ifPresent(e -> {
            e.markPublished(publishedAt);
            events.save(e);
        });
    }

    @Override
    public boolean recordFailure(UUID eventId, String lastError, int maxAttempts, LocalDateTime failedAt) {
        return events.findById(eventId)
                .map(e -> {
                    boolean dead = e.recordFailure(lastError, maxAttempts, failedAt);
                    events.save(e);
                    return dead;
                })
                .orElse(false);
    }
}
