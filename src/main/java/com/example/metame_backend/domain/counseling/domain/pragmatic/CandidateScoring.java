package com.example.metame_backend.domain.counseling.domain.pragmatic;

/**
 * 의미 후보 점수 (명세 §53): Score(h) = w_s·SemanticFit + w_c·ContextFit + w_e·EntityFit + w_p·PragmaticFit
 *                                    + w_m·MetaGate·MetaFit − w_x·ComplexityPenalty
 * 각 적합도는 0~1로 호출자가 계산해 넘긴다. 가중치는 설계 기본값이며 평가로 조정해야 한다.
 */
public final class CandidateScoring {

    /** 설계 기본값. 명세에 값이 없다. */
    public static final Weights DEFAULT = new Weights(0.30, 0.25, 0.15, 0.15, 0.15, 0.10);

    private CandidateScoring() {}

    public record Weights(double semantic, double context, double entity, double pragmatic, double meta,
                          double complexity) {}

    public record Fit(double semanticFit, double contextFit, double entityFit, double pragmaticFit,
                      double metaGate, double metaFit, double complexityPenalty) {}

    public static double score(Fit fit, Weights w) {
        return w.semantic() * clamp01(fit.semanticFit())
                + w.context() * clamp01(fit.contextFit())
                + w.entity() * clamp01(fit.entityFit())
                + w.pragmatic() * clamp01(fit.pragmaticFit())
                + w.meta() * clamp01(fit.metaGate()) * clamp01(fit.metaFit())
                - w.complexity() * clamp01(fit.complexityPenalty());
    }

    static double clamp01(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }
}
