package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;

import java.util.List;
import java.util.UUID;

/** 질문과 관련된 사용자 기억을 고른다 (명세 §42~46). */
public interface MemoryRetrievalUseCase {

    List<RetrievedMemory> retrieve(UUID userId, String query, int limit);

    record RetrievedMemory(String content, InsightType type, double confidence, double score) {}
}
