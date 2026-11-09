package com.example.metame_backend.domain.counseling.domain.feedback;

/** 피드백 사유 (명세 §64). */
public enum FeedbackReason {
    CONTEXT_MISSED,
    MEMORY_WRONG,
    MISUNDERSTOOD_INTENT,
    TOO_SHALLOW,
    TOO_DEEP,
    TOO_LONG,
    TOO_SHORT,
    UNHELPFUL,
    WRONG_TONE,
    OTHER
}
