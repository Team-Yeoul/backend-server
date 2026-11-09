package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface OutboxPort {

    void append(OutboxEvent event);

    /** 아직 발행되지 않은 이벤트를 발생 순서대로 최대 limit개. */
    List<OutboxEvent> findUnpublished(int limit);

    void markPublished(UUID eventId, LocalDateTime publishedAt);
}
