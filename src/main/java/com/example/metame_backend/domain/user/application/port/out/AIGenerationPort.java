package com.example.metame_backend.domain.user.application.port.out;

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
}
