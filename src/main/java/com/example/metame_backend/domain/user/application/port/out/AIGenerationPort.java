package com.example.metame_backend.domain.user.application.port.out;

import java.util.List;
import java.util.Map;

/**
 * AI 텍스트 생성 아웃바운드 포트.
 * <p>
 * 구현체를 교체(Stub → LLM)해도 Application 레이어는 변경 없음 (OCP·DIP 준수).
 * 실제 LLM 연동은 {@code infrastructure/ai_client} 패키지에서 구현한다.
 */
public interface AIGenerationPort {

    /**
     * 온보딩 입력값을 바탕으로 '나의 첫 문장'을 생성한다.
     *
     * @param selfStrength    사용자가 생각하는 자신의 강점
     * @param othersFeedback  타인이 자주 하는 말
     * @param favoriteThing   자신이 좋아한다고 생각하는 것
     * @return AI가 생성한 첫 문장 (예: "나는 ___한 사람이다.")
     */
    String generateFirstSentence(String selfStrength, String othersFeedback, String favoriteThing);

    /**
     * 온보딩 답변 텍스트에서 몬스터 패턴이 드러난 곳을 1건씩 찾는다. 각 건에는 드러났다고 본 이유가 붙는다.
     * <p>
     * 반환된 tag는 {@code catalog}의 코드만 남긴다. 알 수 없는 코드는 호출한 쪽에서 무시한다.
     *
     * @param text    온보딩 답변을 합친 텍스트
     * @param catalog 몬스터 코드 → 설명 (AI가 패턴을 고르는 기준)
     * @return 감지 목록 (드러난 패턴이 없으면 빈 목록)
     */
    List<PatternDetection> detectPatterns(String text, Map<String, String> catalog);

    /**
     * 패턴 감지 1건. 같은 패턴이 여러 번 드러나면 건마다 따로 온다.
     */
    record PatternDetection(String tag, String reason) {
    }
}
