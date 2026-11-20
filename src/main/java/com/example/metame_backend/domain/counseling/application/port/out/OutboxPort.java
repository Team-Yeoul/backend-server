package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface OutboxPort {

    void append(OutboxEvent event);

    /**
     * 아직 발행되지 않았고 실패 확정이 아닌 이벤트를 발생 순서대로 최대 limit개 잠가서 읽는다.
     * 여러 인스턴스가 같은 이벤트를 동시에 처리하지 않도록 트랜잭션 안에서 호출해야 한다.
     */
    List<OutboxEvent> lockUnpublished(int limit);

    void markPublished(UUID eventId, LocalDateTime publishedAt);

    /**
     * 실패를 한 번 기록한다. 시도 횟수가 maxAttempts에 닿으면 실패 확정으로 표시하고 true를 돌려준다.
     * lastError에는 메시지 본문이 아니라 오류 종류만 넣는다.
     */
    boolean recordFailure(UUID eventId, String lastError, int maxAttempts, LocalDateTime failedAt);
}
