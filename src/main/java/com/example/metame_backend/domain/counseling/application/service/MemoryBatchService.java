package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryBatchUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBatchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.analysis.BatchBoundary;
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

    /** 처리 가능한 크기 상한의 근사 (메시지 수). 토큰 기준은 아직 없다. 설계 기본값이다. */
    static final int MAX_MESSAGES_PER_BATCH = 40;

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
        // 아웃박스는 at-least-once로 전달하므로 같은 메시지가 다시 올 수 있다. 이미 배정된 메시지는 무시한다.
        if (batches.isMessageAssigned(messageId)) {
            log.debug("Duplicate message assignment ignored: messageId={}", messageId);
            return;
        }

        Optional<ChatBatch> open = batches.findOpenBatch(branchId, sideThreadId);
        ChatBatch batch;
        if (open.isPresent() && joinsOpenBatch(open.get(), createdAt)) {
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

    /**
     * 유휴 배치를 닫는다. 메시지 배정과 같은 세션 잠금을 잡고, 잠금 뒤에 다시 읽어 여전히 열려 있고 유휴인지 확인한다.
     * 닫힌 배치는 분석 대상이 된다(findPendingAnalysis). 이미 닫혔거나 다시 활동한 배치는 건드리지 않아 여러 번 실행해도 안전하다.
     */
    @Override
    @Transactional
    public int closeIdleBatches(LocalDateTime now) {
        int closed = 0;
        for (ChatBatch idle : batches.findIdleOpenBatches(now.minus(BATCH_TIME_GAP))) {
            if (sessions.findByIdForUpdate(idle.getSessionId()).isEmpty()) {
                continue;
            }
            ChatBatch current = batches.findByIdForUpdate(idle.getBatchId()).orElse(null);
            if (current == null || current.getStatus() != ChatBatchStatus.OPEN
                    || !gapExceeded(current.getUpdatedAt(), now)) {
                continue;
            }
            batches.save(current.close());
            closed++;
        }
        if (closed > 0) {
            log.info("Idle batches closed: count={}", closed);
        }
        return closed;
    }

    // 열린 배치에 붙일지: 시간 간격, 크기 상한, 경계 점수(§19)를 차례로 본다.
    // 경계 점수의 의미 드리프트는 온라인 경로에서 아직 계산하지 않는다(임베딩은 배치 종료 뒤에만 있다).
    // 그래서 점수는 시간 간격만 반영하고, JUDGE(경량 판단)는 아직 없으므로 붙이는 쪽으로 둔다.
    boolean joinsOpenBatch(ChatBatch open, LocalDateTime createdAt) {
        if (gapExceeded(open.getUpdatedAt(), createdAt)) {
            return false;
        }
        if (batches.countMessages(open.getBatchId()) >= MAX_MESSAGES_PER_BATCH) {
            return false;
        }
        long gapMinutes = Duration.between(open.getUpdatedAt(), createdAt).toMinutes();
        double score = BatchBoundary.score(1.0, 0.0, 0.0, BatchBoundary.timeGap(gapMinutes), 0.0);
        return BatchBoundary.decide(score) != BatchBoundary.Decision.NEW_BATCH;
    }

    // 정확히 30분은 같은 배치로 본다 (초과일 때만 닫는다)
    static boolean gapExceeded(LocalDateTime lastMessageAt, LocalDateTime now) {
        return Duration.between(lastMessageAt, now).compareTo(BATCH_TIME_GAP) > 0;
    }
}
