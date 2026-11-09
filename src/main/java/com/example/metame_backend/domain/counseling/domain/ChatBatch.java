package com.example.metame_backend.domain.counseling.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 하나의 국소적인 사고 흐름 (명세 §13). 메인 브랜치 스트림 또는 하나의 사이드 스레드에만 속한다.
 * updatedAt은 배치에 마지막으로 들어온 메시지 시각이다. 시간 간격 경계 판단에 쓴다.
 */
@Getter
@Builder(toBuilder = true)
public class ChatBatch {
    private final UUID batchId;
    private final UUID sessionId;
    private final UUID branchId;
    private final UUID sideThreadId;
    private final ChatBatchStatus status;
    private final BatchEmbeddingState embeddingState;
    /** 분석이 끝난 버전. null이면 아직 분석하지 않은 배치다. */
    private final String analysisVersion;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public ChatBatch close() {
        return toBuilder().status(ChatBatchStatus.CLOSED).build();
    }

    public ChatBatch markAnalyzed(String version) {
        return toBuilder().analysisVersion(version).build();
    }

    public ChatBatch touch(LocalDateTime at) {
        return toBuilder().updatedAt(at).build();
    }
}
