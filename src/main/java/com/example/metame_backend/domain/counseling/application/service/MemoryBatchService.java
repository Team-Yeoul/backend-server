package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryBatchUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * 배치 경계를 규칙으로 정한다 (명세 §19 중 시간 간격 규칙).
 * 의미 변화(SemanticDrift)는 임베딩 비교가 필요해서 아직 쓰지 않는다. 기준은 §89 평가 데이터셋으로 정한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemoryBatchService implements MemoryBatchUseCase {

    /**
     * 마지막 메시지 이후 이 시간을 넘게 조용하면 새 배치로 본다.
     * 근거: 웹 세션 비활동 기준으로 널리 쓰이는 30분 (Wikimedia Research:Session analysis, 1994년 브라우징 연구 유래).
     * LLM 플랫폼 세션 연구도 30분을 기준으로 60·90분에서 결론이 유지되는지 확인했다 (arXiv 2609.23274).
     * 사고 흐름 경계의 직접 근거는 아니므로 §89 평가로 확인한다.
     */
    static final Duration BATCH_TIME_GAP = Duration.ofMinutes(30);

    private final ChatBatchRepositoryPort batches;
    private final ChatSessionRepositoryPort sessions;

    @Override
    @Transactional
    public void assignMessage(UUID sessionId, UUID branchId, UUID sideThreadId, UUID messageId, LocalDateTime createdAt) {
        // 세션 행을 잠가서 같은 스트림에 배치가 두 개 열리는 것을 막는다
        sessions.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "상담 세션을 찾을 수 없습니다."));

        Optional<ChatBatch> open = batches.findOpenBatch(branchId, sideThreadId);
        ChatBatch batch;
        if (open.isPresent() && !gapExceeded(open.get().getUpdatedAt(), createdAt)) {
            batch = open.get();
        } else {
            open.ifPresent(previous -> batches.save(previous.close()));
            batch = batches.save(ChatBatch.builder()
                    .batchId(UUID.randomUUID())
                    .sessionId(sessionId)
                    .branchId(branchId)
                    .sideThreadId(sideThreadId)
                    .status(ChatBatchStatus.OPEN)
                    .embeddingState(BatchEmbeddingState.PENDING)
                    .createdAt(createdAt)
                    .updatedAt(createdAt)
                    .build());
        }

        int sequenceNo = Math.toIntExact(batches.countMessages(batch.getBatchId())) + 1;
        batches.addMessage(batch.getBatchId(), messageId, sequenceNo);
        batches.save(batch.touch(createdAt));
        log.debug("Message assigned to batch: batchId={}, sequenceNo={}", batch.getBatchId(), sequenceNo);
    }

    // 정확히 30분은 같은 배치로 본다 (초과일 때만 닫는다)
    static boolean gapExceeded(LocalDateTime lastMessageAt, LocalDateTime now) {
        return Duration.between(lastMessageAt, now).compareTo(BATCH_TIME_GAP) > 0;
    }
}
