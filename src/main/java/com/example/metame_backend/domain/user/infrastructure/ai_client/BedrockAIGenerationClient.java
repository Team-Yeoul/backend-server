package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Bedrock 기반 AI 생성 클라이언트.
 * <p>
 * 첫 문장은 입력 경로에 따라 나뉜다. 한 문장 소개 경로(강점, 남이 보는 나, 좋아하는 것이 모두 있음)는
 * 온보딩 Flow를 쓰고, 밸런스 게임 경로는 답변 텍스트로 기존 프롬프트를 쓴다.
 * Flow 사용 여부는 {@code ai.bedrock.flow.onboarding.enabled}로 정한다.
 */
@Slf4j
@Component
@Primary
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockAIGenerationClient implements AIGenerationPort {

    private final BedrockClaudeClient bedrockClaudeClient;
    private final BedrockFlowClient bedrockFlowClient;

    @Value("${ai.bedrock.flow.onboarding.enabled:false}")
    private boolean onboardingFlowEnabled;

    @Value("${ai.bedrock.flow.onboarding.flow-id:}")
    private String onboardingFlowId;

    @Value("${ai.bedrock.flow.onboarding.alias-id:}")
    private String onboardingAliasId;

    @Override
    public String generateFirstSentence(FirstSentenceInput input) {
        if (onboardingFlowEnabled && input.hasThreeFields()) {
            return generateWithFlow(input);
        }
        String prompt = buildPrompt(input.profileText());
        String generatedText = bedrockClaudeClient.invoke(prompt, 1024);
        log.info("Bedrock generated first sentence successfully");
        return generatedText;
    }

    private String generateWithFlow(FirstSentenceInput input) {
        JsonNode result = bedrockFlowClient.invoke(
                onboardingFlowId,
                onboardingAliasId,
                Map.of(
                        "onboarding", Map.of(
                                "self_strength", input.selfStrength(),
                                "others_feedback", input.othersFeedback(),
                                "self_interest", input.favoriteThing()
                        )
                )
        );

        String validation = result.path("validation").asText();
        if (!validation.equals("PASS") && !validation.equals("FAIL")) {
            throw new IllegalStateException("Invalid Flow validation result");
        }

        JsonNode finalOutput = result.path("final_output");
        String sentence = finalOutput.path("first_sentence").asText("").trim();
        String status = finalOutput.path("status").asText();
        double confidence = finalOutput.path("confidence").asDouble(-1);

        if (sentence.isBlank()
                || !status.equals("INITIAL_HYPOTHESIS")
                || confidence < 0.20
                || confidence > 0.35) {
            throw new IllegalStateException("Invalid onboarding Flow output");
        }

        log.info("Bedrock Flow generated first sentence successfully");
        return sentence;
    }

    @Override
    public List<PatternDetection> detectPatterns(String text, Map<String, String> catalog) {
        String response = bedrockClaudeClient.invoke(PatternTagSupport.buildPrompt(text, catalog), 1024);
        return PatternTagSupport.parse(response, catalog);
    }

    private String buildPrompt(String profileText) {
        return """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 분석가입니다.
                사용자의 온보딩 답변을 분석하여 "나는 ___한 사람이다" 형식의 한 문장을 생성해주세요.

                [사용자 입력]
                %s

                [생성 규칙]
                1. 반드시 "나는 " 으로 시작하고 "사람이다." 로 끝나야 합니다.
                2. 50자 이내로 간결하게 작성합니다.
                3. 세 가지 입력의 공통점이나 핵심을 추출합니다.
                4. 긍정적이고 자기 이해에 도움이 되는 문장으로 작성합니다.
                5. 추가 설명 없이 한 문장만 출력합니다.

                [출력 예시]
                나는 타인의 감정에 민감하고, 혼자 있을 때 창의력이 높아지는 사람이다.
                """.formatted(profileText);
    }
}
