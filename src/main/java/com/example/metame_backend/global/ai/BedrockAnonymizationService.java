package com.example.metame_backend.global.ai;

import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.anonymization.type", havingValue = "bedrock")
public class BedrockAnonymizationService implements AnonymizationService {

    private final BedrockClaudeClient bedrockClaudeClient;

    @Value("${ai.bedrock.anonymization-model:anthropic.claude-3-haiku-20240307}")
    private String haikuModelId;

    @Override
    public String anonymize(String originalText) {
        if (originalText == null || originalText.isBlank()) {
            return originalText;
        }

        try {
            String prompt = buildAnonymizationPrompt(originalText);
            String anonymized = bedrockClaudeClient.invoke(prompt, 500, haikuModelId);
            log.debug("Text anonymized successfully");
            return anonymized;
        } catch (Exception e) {
            log.warn("Anonymization failed, returning original text: {}", e.getMessage());
            return originalText;
        }
    }

    private String buildAnonymizationPrompt(String originalText) {
        return """
                당신은 텍스트에서 개인정보를 제거하는 전문가입니다.
                다음 텍스트에서 개인정보를 모두 제거하고, 문맥이 유지되도록 익명화하세요.

                제거할 정보:
                - 사람의 이름 (한글/영문)
                - 전화번호
                - 이메일 주소
                - 회사명/조직명
                - 구체적인 지명 (도시, 건물명 등)
                - 고유한 식별자 (ID, 계정번호 등)

                규칙:
                1. 원문의 구조(문장, 문단 구분)를 그대로 유지하세요.
                2. 원문의 의미와 감정은 완전히 유지해야 합니다.
                3. 개인정보만 정확히 제거하고, 나머지는 원문과 동일하게 유지하세요.
                4. 익명화된 텍스트만 출력하세요 (설명이나 마크다운 금지).

                입력 텍스트:
                "%s"

                익명화된 텍스트:""".formatted(originalText);
    }
}
