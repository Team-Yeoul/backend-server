package com.example.metame_backend.domain.counseling.domain.model;

public enum SpeechActType {
    CONTENT,          // 의미있는 내용
    CLARIFICATION,    // 명확화 요청
    CORRECTION,       // 수정/정정
    BACKCHANNEL,      // "응응", "맞아" 등 청취 신호
    PHATIC,           // "안녕" 등 관례적 표현
    TRANSITION        // 주제 전환
}
