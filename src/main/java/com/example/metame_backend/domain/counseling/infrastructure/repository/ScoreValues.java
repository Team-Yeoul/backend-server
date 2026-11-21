package com.example.metame_backend.domain.counseling.infrastructure.repository;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 점수 컬럼 변환. DB는 NUMERIC(5,4)(가중치는 NUMERIC(7,4))이고 도메인은 double을 쓴다.
 * 저장할 때는 소수 4자리로 맞추고, 읽을 때는 null을 0으로 본다(기존 어댑터의 동작과 같다).
 */
final class ScoreValues {

    private static final int SCALE = 4;

    private ScoreValues() {
    }

    static BigDecimal toBigDecimal(Double value) {
        return value == null ? null : BigDecimal.valueOf(value).setScale(SCALE, RoundingMode.HALF_UP);
    }

    static double toDouble(BigDecimal value) {
        return value == null ? 0.0 : value.doubleValue();
    }
}
