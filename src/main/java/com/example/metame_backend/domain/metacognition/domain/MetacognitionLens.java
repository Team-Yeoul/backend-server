package com.example.metame_backend.domain.metacognition.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MetacognitionLens {
    EMOTION("정서", true, 0.9, 1.0),
    SOCIAL_COMPARISON("사회적 비교", true, 0.7, 1.0),
    STRATEGY_REGULATION("전략조절", true, 1.3, 0.75),
    MOTIVATION("동기", true, 1.1, 1.0),
    VALUE_ALIGNMENT("가치정합", true, 1.2, 0.75),
    SYSTEM_ATTRIBUTION("시스템귀인", true, 1.0, 0.75),
    EPISTEMIC_HUMILITY("인식론적 겸손", false, 1.1, 0.5),
    FUTURE_PROJECTION("미래투사", false, 1.1, 0.5),
    COUNTERFACTUAL("반사실", false, 0.9, 0.75),
    SOCIAL_PERSPECTIVE("사회적 관점", false, 0.8, 0.5),
    TIME_PATTERN("시간/패턴", false, 0.9, 0.5);

    private final String displayName;
    private final boolean coreLens;
    private final double importanceWeight;
    private final double reliabilityWeight;
}
