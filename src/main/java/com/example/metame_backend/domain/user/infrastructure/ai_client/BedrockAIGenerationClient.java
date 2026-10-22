package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Primary
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockAIGenerationClient implements AIGenerationPort {

    private final BedrockClaudeClient bedrockClaudeClient;

    @Override
    public String generateFirstSentence(String selfStrength, String othersFeedback, String favoriteThing) {
        String prompt = buildPrompt(selfStrength, othersFeedback, favoriteThing);
        String generatedText = bedrockClaudeClient.invoke(prompt, 1024);
        log.info("Bedrock generated first sentence successfully");
        return generatedText;
    }

    @Override
    public List<PatternDetection> detectPatterns(String text, Map<String, String> catalog) {
        String response = bedrockClaudeClient.invoke(PatternTagSupport.buildPrompt(text, catalog), 1024);
        return PatternTagSupport.parse(response, catalog);
    }

    private String buildPrompt(String selfStrength, String othersFeedback, String favoriteThing) {
        return """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 분석가입니다.
                사용자의 온보딩 답변을 분석하여 "나는 ___한 사람이다" 형식의 한 문장을 생성해주세요.

                [사용자 입력]
                - 내가 생각하는 내 장점: %s
                - 남한테 자주 듣는 말: %s
                - 내가 좋아한다고 생각하는 것: %s

                [생성 규칙]
                1. 반드시 "나는 " 으로 시작하고 "사람이다." 로 끝나야 합니다.
                2. 50자 이내로 간결하게 작성합니다.
                3. 세 가지 입력의 공통점이나 핵심을 추출합니다.
                4. 긍정적이고 자기 이해에 도움이 되는 문장으로 작성합니다.
                5. 추가 설명 없이 한 문장만 출력합니다.

                [출력 예시]
                나는 타인의 감정에 민감하고, 혼자 있을 때 창의력이 높아지는 사람이다.
                """.formatted(selfStrength, othersFeedback, favoriteThing);
    }
}
