package com.example.metame_backend.domain.counseling.domain.analysis;

/**
 * 기억 계층의 수치 규칙 (명세 §28, §31, §32, §33).
 * 모든 상수는 초기 값이다. 평가 데이터셋(§89)으로 조정하기 전까지 임의로 바꾸지 않는다.
 */
public final class MemoryMath {

    /** ACT-R 기저 활성화 감쇠 계수 (Anderson & Schooler, 1991). */
    static final double DECAY_EXPONENT = 0.5;

    /**
     * 안정성 계산에서 지속성이 최대가 되는 근거 수. 문헌 근거를 찾지 못한 설계 기본값이다.
     * §89 평가 데이터셋으로 조정해야 한다.
     */
    public static final int PERSISTENCE_SATURATION = 5;
    /**
     * 사용자가 직접 말하거나 고친 기억의 신뢰도 하한 (§34). 설계 기본값이며 문헌 근거는 없다.
     */
    public static final double USER_STATED_CONFIDENCE = 0.9;

    private MemoryMath() {}

    /** §28: weight = source_reliability × explicitness × independence_factor (각 0~1로 자른다). */
    public static double evidenceWeight(double sourceReliability, double explicitness, double independenceFactor) {
        return clamp01(sourceReliability) * clamp01(explicitness) * clamp01(independenceFactor);
    }

    /**
     * §29: 같은 독립 그룹(같은 사건)에서 이미 k개의 근거가 있으면 새 근거의 독립 계수는 1/(k+1).
     * 같은 사건의 반복 표현이 독립 근거 여러 개로 계산되지 않게 한다.
     */
    public static double independenceFactor(int priorEvidenceInSameGroup) {
        if (priorEvidenceInSameGroup < 0) {
            throw new IllegalArgumentException("priorEvidenceInSameGroup must be >= 0");
        }
        return 1.0 / (priorEvidenceInSameGroup + 1);
    }

    /**
     * §31: Confidence = (S + 1) / (S + O + 2). 근거가 없으면 0.5.
     * 근거: 라플라스 연속 법칙(rule of succession)의 가산 평활. 근거가 없을 때 0.5로 시작한다.
     */
    public static double confidence(double supportWeight, double opposeWeight) {
        if (supportWeight < 0 || opposeWeight < 0) {
            throw new IllegalArgumentException("weights must be >= 0");
        }
        return (supportWeight + 1) / (supportWeight + opposeWeight + 2);
    }

    /**
     * §32: 현재성은 시간이 지날수록 멱법칙으로 줄어든다. 조회 시점에 계산하며 고정 컬럼으로 저장하지 않는다.
     * 공식: (1 + age_days)^(-d), d = 0.5.
     * 근거: ACT-R의 기본 기저 활성화 감쇠 d = 0.5 (Anderson & Schooler, 1991; Anderson, 2007).
     * 나이는 일 단위이고, 미래 시각(음수 나이)은 0일로 본다. 0일이면 1.0이다.
     * 종류별 차등 반감기는 근거를 찾지 못해 쓰지 않는다.
     */
    public static double currentness(double ageDays) {
        double age = Math.max(0, ageDays);
        return Math.pow(1 + age, -DECAY_EXPONENT);
    }

    /**
     * §33: Stability = Persistence × ContextDiversity.
     * Persistence는 지지 근거 수가 PERSISTENCE_SATURATION에 이르면 1이 된다.
     * ContextDiversity는 지지 근거 중 서로 다른 세션 수의 비율이다.
     */
    public static double stability(int supportCount, int distinctSupportSessions) {
        if (supportCount <= 0) {
            return 0;
        }
        double persistence = Math.min(1.0, (double) supportCount / PERSISTENCE_SATURATION);
        double diversity = Math.min(1.0, (double) distinctSupportSessions / supportCount);
        return persistence * diversity;
    }

    /** 인사이트 상태: 반대 근거의 무게가 지지 근거 이상이면 CONTESTED, 아니면 ACTIVE. 근거가 없으면 ACTIVE. */
    public static InsightStatus statusFor(double supportWeight, double opposeWeight) {
        if (opposeWeight > 0 && opposeWeight >= supportWeight) {
            return InsightStatus.CONTESTED;
        }
        return InsightStatus.ACTIVE;
    }

    static double clamp01(double value) {
        if (Double.isNaN(value)) {
            return 0;
        }
        return Math.max(0, Math.min(1, value));
    }
}
