package com.example.metame_backend.domain.counseling.domain.analysis;

/**
 * 사용자 진술 근거의 종류 (명세 §34 우선순위).
 * AUTO_INFERENCE < REPEATED_INFERENCE < EXPLICIT_STATEMENT < EXPLICIT_CORRECTION.
 * 분석이 추론한 근거는 이 값이 null이다(추론 등급). 사용자가 직접 말하거나 고친 근거만 이 값을 가진다.
 */
public enum UserStatementKind {
    EXPLICIT_STATEMENT,
    EXPLICIT_CORRECTION
}
