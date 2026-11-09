package com.example.metame_backend.domain.counseling.domain.branch;

/** 브랜치 사이의 의미 관계 (명세 §9). EXPLORATORY는 단순 탐색 확장이라 관계로 보지 않는다. */
public enum BranchRelationType {
    AMBIVALENCE,
    UNCERTAINTY,
    CHANGE,
    ALTERNATIVE_PERSPECTIVE,
    EXPLORATORY,
    NONE;

    /** 저장할 가치가 있는 관계인지. EXPLORATORY와 NONE은 저장하지 않는다. */
    public boolean isStored() {
        return this != EXPLORATORY && this != NONE;
    }
}
