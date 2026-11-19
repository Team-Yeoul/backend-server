package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryBatchUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 메시지가 오지 않아 열린 채로 남은 배치를 주기적으로 닫는다 (명세 §13, §84).
 * 닫는 기준과 방법은 MemoryBatchService.closeIdleBatches와 같다. 닫힌 배치는 분석 워커가 가져간다.
 */
@Component
@RequiredArgsConstructor
public class IdleBatchCloser {

    private final MemoryBatchUseCase memoryBatches;

    @Scheduled(fixedDelayString = "${ai.memory.batch-close.delay-ms:60000}")
    public void closeIdle() {
        memoryBatches.closeIdleBatches(LocalDateTime.now());
    }
}
