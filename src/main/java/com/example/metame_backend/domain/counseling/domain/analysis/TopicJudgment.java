package com.example.metame_backend.domain.counseling.domain.analysis;

/**
 * 새 주제 후보와 기존 주제의 관계 판단 (명세 §36).
 * CHILD_OF: 새 주제가 기존 주제의 하위다. PARENT_OF: 새 주제가 기존 주제를 포함하는 상위다.
 * 판단이 애매하거나 해석할 수 없으면 DISTINCT로 둔다(잘못 합치지 않는 쪽).
 */
public enum TopicJudgment {
    SAME,
    CHILD_OF,
    PARENT_OF,
    RELATED,
    DISTINCT
}
