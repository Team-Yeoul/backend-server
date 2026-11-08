package com.example.metame_backend.domain.counseling.domain.analysis;

/** 인사이트 상태 (명세 §26). SUPERSEDED와 RETRACTED는 사용자 정정 기능에서 설정한다. */
public enum InsightStatus {
    ACTIVE,
    CONTESTED,
    SUPERSEDED,
    RETRACTED
}
