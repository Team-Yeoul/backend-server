package com.example.metame_backend.domain.counseling.domain.router;

/**
 * 모델 등급 (명세 §75). 순서가 곧 능력 순서다.
 * LOCAL은 명세의 OLLAMA다. Ollama를 제거했으므로 모델 없이 규칙으로 처리하는 등급이다.
 * MULTI_AGENT_SONNET은 여러 Haiku 분석 후 Sonnet 종합이다. 실행기는 아직 없어서 SONNET으로 대체된다.
 */
public enum ModelTier {
    LOCAL,
    HAIKU,
    SONNET,
    MULTI_AGENT_SONNET;

    public static ModelTier min(ModelTier a, ModelTier b) {
        return a.ordinal() <= b.ordinal() ? a : b;
    }
}
