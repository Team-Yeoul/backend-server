package com.example.metame_backend.domain.counseling.domain.trace;

import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;

import java.util.UUID;

/**
 * 상담 답변 한 개의 추적 기록 (명세 §66). 선택된 의도(질문 유형), 실행 경로, 모델, 정책 버전을 남긴다.
 * 의도 가설, 문맥 해상도, 응답 깊이 같은 항목은 해당 기능이 생기면 채운다.
 */
public record ResponseTrace(UUID assistantMessageId, QueryType selectedIntent, String executionRoute,
                            String modelProvider, String modelId, String retrievalPolicyVersion) {}
