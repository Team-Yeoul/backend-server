package com.example.metame_backend.domain.counseling.domain.router;

/**
 * 모델 라우터 (명세 §75~77, §81).
 * 복잡도 점수 = a·모호성 + b·그래프 복잡도 + c·근거 충돌 + d·시간 추론 + e·요청 분석 깊이 (§76).
 * 필요 등급은 점수 구간으로 정하고, 실제 등급은 min(필요 등급, 플랜 최대, 남은 예산)이다 (§81).
 * 가중치와 구간 경계는 설계 기본값이다. 정책 숫자는 사용자 결정에 따라 바뀔 수 있다.
 */
public final class ModelRouter {

    public static final Weights DEFAULT_WEIGHTS = new Weights(0.25, 0.20, 0.20, 0.20, 0.15);

    private ModelRouter() {}

    public record Weights(double ambiguity, double graph, double conflict, double temporal, double depth) {}

    /** 모든 값은 0~1. 계산하지 못한 값은 0으로 둔다(해당 복잡도는 더해지지 않는다). */
    public record Features(double ambiguity, double graphComplexity, double evidenceConflict,
                           double temporalReasoning, double requestedDepth) {}

    public static double complexity(Features f, Weights w) {
        return w.ambiguity() * clamp01(f.ambiguity())
                + w.graph() * clamp01(f.graphComplexity())
                + w.conflict() * clamp01(f.evidenceConflict())
                + w.temporal() * clamp01(f.temporalReasoning())
                + w.depth() * clamp01(f.requestedDepth());
    }

    /** 점수 구간: 0.25 미만 LOCAL, 0.55 미만 HAIKU, 0.80 미만 SONNET, 그 이상 MULTI_AGENT_SONNET. */
    public static ModelTier requiredTier(double complexity) {
        if (complexity < 0.25) {
            return ModelTier.LOCAL;
        }
        if (complexity < 0.55) {
            return ModelTier.HAIKU;
        }
        if (complexity < 0.80) {
            return ModelTier.SONNET;
        }
        return ModelTier.MULTI_AGENT_SONNET;
    }

    /** 실제 등급 = min(필요 등급, 플랜 최대, 남은 예산 등급). */
    public static ModelTier actualTier(ModelTier required, Plan plan, ModelTier remainingBudget) {
        return ModelTier.min(ModelTier.min(required, plan.maxReasoningTier()), remainingBudget);
    }

    static double clamp01(double v) {
        return Double.isNaN(v) ? 0 : Math.max(0, Math.min(1, v));
    }
}
