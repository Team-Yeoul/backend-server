package com.example.metame_backend.domain.counseling.domain.router;

/** 구독 플랜별 최대 추론 등급 (명세 §77). */
public enum Plan {
    FREE(ModelTier.HAIKU),
    PRO(ModelTier.SONNET),
    SUPER(ModelTier.MULTI_AGENT_SONNET);

    private final ModelTier maxReasoningTier;

    Plan(ModelTier maxReasoningTier) {
        this.maxReasoningTier = maxReasoningTier;
    }

    public ModelTier maxReasoningTier() {
        return maxReasoningTier;
    }
}
