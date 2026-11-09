package com.example.metame_backend.domain.counseling.domain.metacog;

/**
 * 메타인지 프로필의 영향 게이트 (명세 §54). 근거가 없으면 0에 가깝다.
 * 게이트 = 신뢰도 × min(1, 근거 수 / 5). 메타인지는 약한 사전 정보일 뿐이다.
 */
public final class MetaGate {

    static final int EVIDENCE_SATURATION = 5;

    private MetaGate() {}

    public static double of(double confidence, int evidenceCount) {
        if (evidenceCount <= 0 || Double.isNaN(confidence)) {
            return 0;
        }
        double clampedConfidence = Math.max(0, Math.min(1, confidence));
        return clampedConfidence * Math.min(1.0, (double) evidenceCount / EVIDENCE_SATURATION);
    }
}
