package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryBatchUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.OutboxPort;
import com.example.metame_backend.domain.counseling.domain.outbox.MessagePersistedPayload;
import com.example.metame_backend.domain.counseling.domain.outbox.OutboxEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 아웃박스 이벤트를 발생 순서대로 처리한다 (명세 §85).
 * 메시지 배치 소속은 이 워커가 정한다. 요청 경로에서 세션 잠금을 잡지 않으므로 응답 지연이 줄어든다.
 * 한 이벤트가 실패하면 뒤의 이벤트를 넘기지 않는다. 같은 스트림의 순서가 바뀌면 배치가 틀어지기 때문이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    static final int BATCH_SIZE = 50;

    private final OutboxPort outbox;
    private final MemoryBatchUseCase memoryBatches;

    @Scheduled(fixedDelayString = "${ai.outbox.delay-ms:2000}")
    public void publishPending() {
        publish();
    }

    /** 발행한 이벤트 수. 실패하면 거기서 멈추고 나머지는 다음 주기에 처리한다. */
    public int publish() {
        int published = 0;
        for (OutboxEvent event : outbox.findUnpublished(BATCH_SIZE)) {
            try {
                handle(event);
                outbox.markPublished(event.eventId(), LocalDateTime.now());
                published++;
            } catch (RuntimeException e) {
                log.warn("Outbox event failed, will retry in order: eventId={}, reason={}", event.eventId(), e.getMessage());
                break;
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
