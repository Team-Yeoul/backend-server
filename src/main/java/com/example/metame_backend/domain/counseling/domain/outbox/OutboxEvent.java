package com.example.metame_backend.domain.counseling.domain.outbox;

import java.time.LocalDateTime;
import java.util.UUID;

/** 아웃박스 이벤트 한 개. payload는 이벤트 종류별 JSON이다. */
public record OutboxEvent(UUID eventId, String eventType, UUID aggregateId, String payload, LocalDateTime createdAt) {

    public static final String MESSAGE_PERSISTED = "MESSAGE_PERSISTED";
}
