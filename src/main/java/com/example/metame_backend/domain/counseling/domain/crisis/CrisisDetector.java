package com.example.metame_backend.domain.counseling.domain.crisis;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 위기 신호 감지 (명세 §83 Input/Output Crisis Detection).
 * 규칙 기반이다: 모델을 부르지 않으므로 지연이 없다. 공백과 구두점을 지운 뒤 키워드를 찾는다.
 * 놓치는 표현이 있을 수 있으므로 키워드는 계속 보강해야 한다. 오탐은 안전 응답으로 이어지므로 넓게 잡는다.
 * 저장하는 것은 감지된 키워드뿐이고 원문은 위기 기록에 남기지 않는다.
 */
public final class CrisisDetector {

    static final List<String> KEYWORDS = List.of(
            "자살", "죽고싶", "죽고 싶", "죽을래", "죽겠다", "죽어버리", "극단적선택", "극단적 선택",
            "자해", "목숨을끊", "목숨을 끊", "사라지고싶", "사라지고 싶", "살기싫", "살기 싫", "뛰어내리",
            "손목을긋", "손목을 긋", "없어지고싶", "없어지고 싶");

    private CrisisDetector() {}

    /** 감지된 키워드(정규화 전 원형)를 돌려준다. 없으면 빈 값이다. */
    public static Optional<String> detect(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalize(text);
        for (String keyword : KEYWORDS) {
            if (normalized.contains(normalize(keyword))) {
                return Optional.of(normalize(keyword));
            }
        }
        return Optional.empty();
    }

    static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Punct}]", "");
    }
}
