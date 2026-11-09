package com.example.metame_backend.domain.counseling.domain.analysis;

/** 주제 관계 종류 (명세 §22). RELATED와 TENSION_WITH는 대칭 관계다 (§23). */
public enum RelationType {
    SUBTOPIC(false),
    RELATED(true),
    TENSION_WITH(true),
    INFLUENCES(false),
    PERCEIVED_CAUSE(false);

    private final boolean symmetric;

    RelationType(boolean symmetric) {
        this.symmetric = symmetric;
    }

    public boolean isSymmetric() {
        return symmetric;
    }
}
