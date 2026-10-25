package com.example.metame_backend.domain.counseling.domain;

/** 배치 임베딩 처리 상태. DONE은 계산 완료 또는 내용이 없어 생략한 경우 모두 포함한다. */
public enum BatchEmbeddingState {
    PENDING,
    DONE
}
