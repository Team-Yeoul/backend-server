package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;

import java.util.List;
import java.util.UUID;

/** 질문과 관련된 사용자 기억을 고른다 (명세 §42~46). */
public interface MemoryRetrievalUseCase {

    default List<RetrievedMemory> retrieve(UUID userId, String query, int limit) {
        return search(userId, query, limit).memories();
    }

    /** 질문 유형과 고른 기억을 함께 돌려준다. 응답 추적에 질문 유형을 남기려고 따로 둔다. */
    default RetrievalResult search(UUID userId, String query, int limit) {
        return search(userId, query, null, limit);
    }

    /**
     * sideThreadId가 있으면 그 사이드 스레드에서 생긴 기억의 점수를 조금 올린다 (§63 ContextAffinity).
     * sideThreadId가 null이면 일반 검색과 같다.
     */
    RetrievalResult search(UUID userId, String query, UUID sideThreadId, int limit);

    record RetrievedMemory(String content, InsightType type, double confidence, double score) {}

    record RetrievalResult(QueryType queryType, List<RetrievedMemory> memories) {}
}
