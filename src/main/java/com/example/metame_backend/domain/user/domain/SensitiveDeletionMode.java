package com.example.metame_backend.domain.user.domain;

/**
 * 민감정보 동의를 철회할 때 데이터를 지우는 방식.
 * <ul>
 *   <li>IMMEDIATE: 철회 즉시 기록·AI 분석·AI 대화를 파기한다.</li>
 *   <li>DELAYED: 1개월 동안 보관(조회와 AI 처리는 막음)한 뒤 파기한다. 보관 동의가 필요하다.</li>
 * </ul>
 */
public enum SensitiveDeletionMode {
    IMMEDIATE,
    DELAYED
}
