package com.example.metame_backend.domain.counseling.application.port.in;

import java.time.LocalDateTime;
import java.util.UUID;

public interface MemoryBatchUseCase {
    /** 새 메시지를 스트림의 열린 배치에 넣는다. 시간 간격이 기준을 넘으면 배치를 닫고 새로 연다. */
    void assignMessage(UUID sessionId, UUID branchId, UUID sideThreadId, UUID messageId, LocalDateTime createdAt);

    /** 마지막 활동 후 배치 간격(30분)을 넘긴 열린 배치를 닫는다. 닫은 배치 수를 돌려준다 (§13, §94). */
    int closeIdleBatches(LocalDateTime now);
}
