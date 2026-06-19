package com.example.metame_backend.domain.user.domain;

/**
 * 별명 유형 (3개의 거울)
 */
public enum NicknameType {
    SELF,
    AI,
    OTHERS;

    /** AI 타입은 서버 내부에서만 생성 가능하므로 API 경유 직접 생성 불가 */
    public boolean isManuallyCreatable() {
        return this != AI;
    }

    /** SELF 타입은 대상 사용자 본인만 작성 가능 */
    public boolean requiresSelfCreation() {
        return this == SELF;
    }
}
