package com.example.metame_backend.global.ai;

public interface AnonymizationService {

    /**
     * 입력 텍스트에서 개인정보(이름, 전화번호, 이메일 등)를 제거하고 익명화된 텍스트를 반환한다.
     * 원본은 보존되고, 익명화본만 LLM 분석에 전달된다.
     */
    String anonymize(String originalText);
}
