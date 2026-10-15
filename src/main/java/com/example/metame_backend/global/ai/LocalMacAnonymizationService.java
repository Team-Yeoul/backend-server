package com.example.metame_backend.global.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.anonymization.type", havingValue = "local-mac")
public class LocalMacAnonymizationService implements AnonymizationService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${ai.anonymization.mac.base-url:http://10.150.2.105:11434}")
    private String macBaseUrl;

    @Value("${ai.anonymization.mac.model:mistral}")
    private String model;

    // 정규식 패턴 (전화번호, 이메일, 주민번호 등)
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\b\\d{2,3}-\\d{3,4}-\\d{4}\\b");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    private static final Pattern SSN_PATTERN = Pattern.compile("\\d{6}-[1-4]\\d{6}");
    private static final Pattern BANK_ACCOUNT_PATTERN = Pattern.compile("\\d{3,4}-\\d{2,4}-\\d{6,}");
    private static final Pattern PASSPORT_PATTERN = Pattern.compile("\\b[A-Z]{2}\\d{7}\\b");

    @Override
    public String anonymize(String originalText) {
        if (originalText == null || originalText.isBlank()) {
            return originalText;
        }

        // 1단계: 서버 단계에서 정규식으로 전화번호, 이메일 등 마스킹 (1차 방어)
        String maskedText = maskSensitiveData(originalText);

        try {
            // 2단계: Ollama로 추가 익명화 시도 (2차 방어)
            String prompt = buildAnonymizationPrompt(maskedText);
            String result = callOllamaAPI(prompt);
            log.debug("Text anonymized successfully by local Mac Ollama");
            return result;
        } catch (Exception e) {
            log.error("❌ Local Mac anonymization FAILED on {} with model {} - cannot proceed without PII anonymization: {}",
                    macBaseUrl, model, e.getMessage(), e);
            throw new AnonymizationUnavailableException(
                    "Text anonymization service temporarily unavailable. PII protection requires local processing.", e);
        }
    }

    private String maskSensitiveData(String text) {
        text = PHONE_PATTERN.matcher(text).replaceAll("[전화번호]");
        text = EMAIL_PATTERN.matcher(text).replaceAll("[이메일]");
        text = SSN_PATTERN.matcher(text).replaceAll("[주민번호]");
        text = BANK_ACCOUNT_PATTERN.matcher(text).replaceAll("[계좌번호]");
        text = PASSPORT_PATTERN.matcher(text).replaceAll("[여권번호]");
        return text;
    }

    private String callOllamaAPI(String prompt) throws Exception {
        String url = macBaseUrl + "/api/generate";

        Map<String, Object> request = new HashMap<>();
        request.put("model", model);
        request.put("prompt", prompt);
        request.put("stream", false);

        Map<String, Object> response = restTemplate.postForObject(
                url,
                request,
                Map.class
        );

        if (response == null || !response.containsKey("response")) {
            throw new RuntimeException("Invalid Ollama response");
        }

        return response.get("response").toString().trim();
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
