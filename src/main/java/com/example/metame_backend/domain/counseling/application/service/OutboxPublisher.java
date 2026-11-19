package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryBatchUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.OutboxPort;
import com.example.metame_backend.domain.counseling.domain.outbox.MessagePersistedPayload;
import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 아웃박스 이벤트를 발생 순서대로 처리한다 (명세 §85).
 * 메시지 배치 소속은 이 워커가 정한다. 요청 경로에서 세션 잠금을 잡지 않으므로 응답 지연이 줄어든다.
 *
 * 순서와 실패 규칙:
 * - 한 실행 안에서는 순서대로 처리하고, 재시도가 남은 이벤트가 실패하면 뒤를 넘기지 않고 멈춘다.
 * - 실패할 때마다 시도 횟수와 오류 종류를 남긴다. MAX_ATTEMPTS번 실패하면 실패 확정으로 표시하고 건너뛴다.
 *   영구 실패 이벤트(예: 세션이 이미 삭제됨)가 뒤 이벤트를 영원히 막지 않게 하기 위해서다.
 *
 * 여러 인스턴스 안전성:
 * - 이벤트 조회는 FOR UPDATE SKIP LOCKED로 잠그고, 잠금을 쥔 트랜잭션 안에서 처리한다.
 * - 이벤트 처리는 자체 트랜잭션(REQUIRES_NEW)으로 돌린다. 처리가 실패해도 재시도 기록은 잠금 트랜잭션에 남는다.
 * - 처리 뒤 커밋 전에 죽으면 같은 이벤트가 다시 온다(at-least-once). 소비자(MemoryBatchService.assignMessage)가 중복을 무시한다.
 */
@Slf4j
@Component
public class OutboxPublisher {

    static final int BATCH_SIZE = 50;
    /** 이 횟수만큼 실패하면 실패 확정으로 보고 더 이상 재시도하지 않는다. */
    static final int MAX_ATTEMPTS = 5;
    /**
     * 한 실행에서 발행할 최대 이벤트 수. 스트림마다 맨 앞 이벤트 하나만 잡히므로 한 스트림만 있으면 조회 한 번에
     * 한 건씩 나온다. 이 상한이 없으면 긴 스트림 한 개가 긴 실행을 만들고, 너무 작으면 적체가 길어진다.
     */
    static final int MAX_EVENTS_PER_RUN = 500;

    private final OutboxPort outbox;
    private final MemoryBatchUseCase memoryBatches;
    // 잠금을 쥐고 한 번의 실행 전체를 감싸는 트랜잭션
    private final TransactionTemplate runTx;
    // 이벤트 한 건의 처리는 독립 트랜잭션이다. 실패가 잠금 트랜잭션을 롤백 전용으로 만들지 않게 한다.
    private final TransactionTemplate eventTx;

    public OutboxPublisher(OutboxPort outbox, MemoryBatchUseCase memoryBatches, PlatformTransactionManager txManager) {
        this.outbox = outbox;
        this.memoryBatches = memoryBatches;
        this.runTx = new TransactionTemplate(txManager);
        this.eventTx = new TransactionTemplate(txManager);
        this.eventTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(fixedDelayString = "${ai.outbox.delay-ms:2000}")
    public void publishPending() {
        publish();
    }

    /** 발행한 이벤트 수. 재시도가 남은 실패에서는 거기서 멈추고, 실패 확정된 이벤트는 건너뛴다. */
    public int publish() {
        Integer published = runTx.execute(status -> drain());
        return published == null ? 0 : published;
    }

    private int drain() {
        int published = 0;
        // 상한은 처리 시도(성공, 실패, 실패 확정 모두) 기준으로 센다. 성공 수는 반환값으로만 쓴다.
        int attempted = 0;
        // 조회는 스트림마다 맨 앞 이벤트만 잠근다. 한 건을 발행하면 같은 스트림의 다음 이벤트가 앞이 되므로
        // 같은 실행 안에서 다시 조회해 이어 처리한다. 재시도가 남은 실패가 있으면 전체를 멈춘다.
        while (attempted < MAX_EVENTS_PER_RUN) {
            List<OutboxEvent> claimed = outbox.lockUnpublished(BATCH_SIZE);
            if (claimed.isEmpty()) {
                break;
            }
            for (OutboxEvent event : claimed) {
                // 예산을 다 쓴 뒤에는 잠금만 잡고 처리하지 않는다(잠금은 트랜잭션 종료 때 풀린다)
                if (attempted >= MAX_EVENTS_PER_RUN) {
                    return published;
                }
                attempted++;
                try {
                    eventTx.executeWithoutResult(status -> handle(event));
                } catch (RuntimeException e) {
                    // 메시지 본문이 로그나 DB에 남지 않도록 예외 종류만 기록한다
                    String errorKind = e.getClass().getSimpleName();
                    boolean dead = outbox.recordFailure(event.eventId(), errorKind, MAX_ATTEMPTS, LocalDateTime.now());
                    if (dead) {
                        log.error("Outbox event dead after {} attempts, skipped: eventId={}, eventType={}, error={}",
                                MAX_ATTEMPTS, event.eventId(), event.eventType(), errorKind);
                        continue;
                    }
                    log.warn("Outbox event failed, will retry in order: eventId={}, eventType={}, error={}",
                            event.eventId(), event.eventType(), errorKind);
                    return published;
                }
                outbox.markPublished(event.eventId(), LocalDateTime.now());
                published++;
            }
        }
        return published;
    }

    private void handle(OutboxEvent event) {
        if (OutboxEvent.MESSAGE_PERSISTED.equals(event.eventType())) {
            MessagePersistedPayload payload = MessagePersistedPayload.fromJson(event.payload());
            memoryBatches.assignMessage(payload.sessionId(), payload.branchId(), payload.sideThreadId(),
                    event.aggregateId(), payload.createdAt());
            return;
        }
        throw new IllegalStateException("알 수 없는 아웃박스 이벤트: " + event.eventType());
    }
}
