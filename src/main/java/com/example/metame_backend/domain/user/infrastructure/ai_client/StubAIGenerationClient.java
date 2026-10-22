package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * AIGenerationPort 스텁 구현체.
 * <p>
 * TODO: LLM API(GPT-4o-mini / Claude Sonnet) 연동 시 이 클래스를 대체하거나
 *       {@code @Primary}를 붙인 실제 구현체로 교체한다.
 *       교체 시 Application 레이어(OnboardingService 등)는 수정 불필요.
 */
@Slf4j
@Component
public class StubAIGenerationClient implements AIGenerationPort {

    @Override
    public String generateFirstSentence(FirstSentenceInput input) {
        log.warn("[STUB] AI 생성 미연동 — 실제 LLM 호출로 교체 필요");
        return "나는 " + input.profileText().lines().findFirst().orElse("").strip() + "을(를) 바탕으로 성장하는 사람이다.";
    }

    @Override
    public List<PatternDetection> detectPatterns(String text, Map<String, String> catalog) {
        log.warn("[STUB] 패턴 분석 미연동 — 빈 결과를 반환하면 코그니는 무작위로 배정됨");
        return List.of();
    }
}
