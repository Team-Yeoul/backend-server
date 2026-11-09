package com.example.metame_backend.domain.counseling.domain.pragmatic;

/**
 * 사용자의 대화 실용 특성 (명세 §51). 각 값은 0~1이며 기본값은 중립 0.5다.
 * 관찰로 채우는 값이며, 관찰이 없으면 중립으로 둔다.
 */
public record PragmaticProfile(double literalness, double indirectness, double ellipsisTendency,
                               double contextCompression, double phaticUsage, double probingTendency,
                               double ironyHumorTendency, double directness, double clarificationPreference,
                               double expectedResponseDepth) {

    public static final double NEUTRAL = 0.5;

    public static PragmaticProfile neutral() {
        return new PragmaticProfile(NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL, NEUTRAL,
                NEUTRAL, NEUTRAL);
    }
}
