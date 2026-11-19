package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutboxEventEntity {

    @Id
    @Column(name = "event_id", columnDefinition = "uuid")
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "aggregate_id", nullable = false, columnDefinition = "uuid")
    private UUID aggregateId;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    // 처리 시도 횟수와 마지막 오류 종류(예외 클래스명). 메시지 본문은 남기지 않는다.
    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "last_error", length = 500)
    private String lastError;

    // 한도를 넘어 실패 확정된 시각. 값이 있으면 더 이상 재시도하지 않는다.
    @Column(name = "failed_at")
    private LocalDateTime failedAt;

    // 순서를 지킬 단위(세션·브랜치·사이드 스레드). 같은 스트림의 이벤트는 발생 순서대로만 발행한다.
    @Column(name = "stream_key", nullable = false, length = 200)
    private String streamKey;

    public void markPublished(LocalDateTime at) {
        this.publishedAt = at;
    }

    /** 실패를 한 번 기록한다. 시도 횟수가 한도에 닿으면 실패 확정(failed_at)으로 표시하고 true를 돌려준다. */
    public boolean recordFailure(String error, int maxAttempts, LocalDateTime at) {
        this.attemptCount++;
        this.lastError = error == null ? null : error.substring(0, Math.min(error.length(), 500));
        if (this.attemptCount >= maxAttempts) {
            this.failedAt = at;
            return true;
        }
        return false;
    }
}
