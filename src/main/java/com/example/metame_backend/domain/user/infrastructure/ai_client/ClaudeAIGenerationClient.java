package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Claude API 기반 AI 텍스트 생성 클라이언트.
 * <p>
 * 환경변수 {@code AI_PROVIDER=claude}가 설정되면 활성화되며,
 * {@code @Primary}로 StubAIGenerationClient보다 우선 주입된다.
 */
@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "claude")
public class ClaudeAIGenerationClient implements AIGenerationPort {

    private static final String CLAUDE_API_URL = "https://api.anthropic.com/v1/messages";
    private static final String CLAUDE_VERSION = "2023-06-01";
    private static final String DEFAULT_MODEL = "claude-sonnet-4-20250514";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final String model;

    public ClaudeAIGenerationClient(
            @Value("${ai.claude.api-key}") String apiKey,
            @Value("${ai.claude.model:" + DEFAULT_MODEL + "}") String model) {
        this.model = model;
        this.webClient = WebClient.builder()
                .baseUrl(CLAUDE_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("x-api-key", apiKey)
                .defaultHeader("anthropic-version", CLAUDE_VERSION)
                .build();
        log.info("ClaudeAIGenerationClient initialized with model: {}", model);
    }

    @Override
    public String generateFirstSentence(String selfStrength, String othersFeedback, String favoriteThing) {
        String prompt = buildPrompt(selfStrength, othersFeedback, favoriteThing);

        ClaudeRequest request = new ClaudeRequest(
                model,
                1024,
                List.of(new Message("user", prompt))
        );

        try {
            ClaudeResponse response = webClient.post()
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(ClaudeResponse.class)
                    .timeout(TIMEOUT)
                    .block();

            if (response == null || response.content() == null || response.content().isEmpty()) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "Claude API 응답이 비어있습니다.");
            }

            String generatedText = response.content().get(0).text();
            log.info("Claude generated first sentence successfully");
            return generatedText.trim();

        } catch (WebClientResponseException e) {
            log.error("Claude API error: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED,
                    "Claude API 호출 실패: " + e.getStatusCode());
        } catch (Exception e) {
            log.error("Claude API unexpected error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED,
                    "Claude API 호출 중 오류 발생: " + e.getMessage());
        }
    }

    @Override
    public List<PatternDetection> detectPatterns(String text, Map<String, String> catalog) {
        ClaudeRequest request = new ClaudeRequest(
                model,
                1024,
                List.of(new Message("user", PatternTagSupport.buildPrompt(text, catalog)))
        );

        ClaudeResponse response = webClient.post()
                .bodyValue(request)
                .retrieve()
                .bodyToMono(ClaudeResponse.class)
                .timeout(TIMEOUT)
                .block();

        if (response == null || response.content() == null || response.content().isEmpty()) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "Claude API 응답이 비어있습니다.");
        }
        return PatternTagSupport.parse(response.content().get(0).text(), catalog);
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

    // Claude API Request/Response DTOs
    private record ClaudeRequest(
            String model,
            @JsonProperty("max_tokens") int maxTokens,
            List<Message> messages
    ) {}

    private record Message(String role, String content) {}

    private record ClaudeResponse(
            String id,
            String type,
            String role,
            List<ContentBlock> content,
            String model,
            @JsonProperty("stop_reason") String stopReason
    ) {}

    private record ContentBlock(String type, String text) {}
}
