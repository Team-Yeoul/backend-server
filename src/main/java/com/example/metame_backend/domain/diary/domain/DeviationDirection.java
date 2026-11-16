package com.example.metame_backend.domain.diary.domain;

public enum DeviationDirection {
    /** 예측이 실제보다 높았음 (실제 − 예측 < 0) */
    OVER_PREDICTED,
    /** 예측이 실제보다 낮았음 (실제 − 예측 > 0) */
    UNDER_PREDICTED
}
