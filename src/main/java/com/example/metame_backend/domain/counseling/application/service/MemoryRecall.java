package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.UUID;

/** 상담 답변마다 참고할 기억을 고른다. 본 상담, 사이드 스레드, 임시 채팅이 같은 규칙을 쓴다. */
@Slf4j
final class MemoryRecall {

    static final int MAX_RECALLED_MEMORIES = 3;

    private MemoryRecall() {}

    /**
     * 문맥의 마지막 발화를 질문으로 삼아 기억을 고른다.
     * 검색 실패가 답변 실패로 번지지 않도록 빈 목록으로 대체한다.
     */
    static List<String> forTurns(MemoryRetrievalUseCase memories, UUID userId, List<CounselingAIPort.Turn> turns) {
        return forTurns(memories, userId, turns, null);
    }

    static List<String> forTurns(MemoryRetrievalUseCase memories, UUID userId, List<CounselingAIPort.Turn> turns,
                                 UUID sideThreadId) {
        return search(memories, userId, turns, sideThreadId).memories().stream()
                .map(MemoryRetrievalUseCase.RetrievedMemory::content)
                .toList();
    }

    /** 질문 유형과 기억을 함께 고른다. 실패하면 일반 대화이고 기억은 없다. */
    static MemoryRetrievalUseCase.RetrievalResult search(MemoryRetrievalUseCase memories, UUID userId,
                                                         List<CounselingAIPort.Turn> turns) {
        return search(memories, userId, turns, null);
    }

    static MemoryRetrievalUseCase.RetrievalResult search(MemoryRetrievalUseCase memories, UUID userId,
                                                         List<CounselingAIPort.Turn> turns, UUID sideThreadId) {
        MemoryRetrievalUseCase.RetrievalResult empty =
                new MemoryRetrievalUseCase.RetrievalResult(QueryType.OPEN_CONVERSATION, List.of());
        if (turns == null || turns.isEmpty()) {
            return empty;
        }
        String query = turns.get(turns.size() - 1).content();
        try {
            MemoryRetrievalUseCase.RetrievalResult result = memories.search(userId, query, sideThreadId, MAX_RECALLED_MEMORIES);
            return result == null ? empty : result;
        } catch (RuntimeException e) {
            log.warn("Memory recall failed; replying without memories: userId={}", userId, e);
            return empty;
        }
    }
}
