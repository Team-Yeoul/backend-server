package com.example.metame_backend.domain.counseling.domain.response;

import java.util.Optional;

/**
 * 외부 응답 깊이 (명세 §57, §58). 내부 해석 깊이와 따로 본다.
 * 우선순위: 현재 명시적 요구 > 현재 세션 맥락 > 주제별 사용자 패턴 > 전역 사용자 패턴 > 메타인지 사전 정보.
 */
public enum ResponseDepth {
    BRIEF,
    STANDARD,
    DETAILED;

    public static final ResponseDepth FALLBACK = STANDARD;

    /** 가장 높은 우선순위의 값을 고른다. 모두 없으면 FALLBACK이다. */
    @SafeVarargs
    public static ResponseDepth resolve(Optional<ResponseDepth>... byPriority) {
        for (Optional<ResponseDepth> candidate : byPriority) {
            if (candidate != null && candidate.isPresent()) {
                return candidate.get();
            }
        }
        return FALLBACK;
    }
}
