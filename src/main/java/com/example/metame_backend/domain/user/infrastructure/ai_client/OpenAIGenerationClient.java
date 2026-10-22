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
 * OpenAI GPT 기반 AI 텍스트 생성 클라이언트.
 * <p>
 * 환경변수 {@code AI_PROVIDER=openai}가 설정되면 활성화된다.
 */
@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "openai")
public class OpenAIGenerationClient implements AIGenerationPort {

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final String model;

    public OpenAIGenerationClient(
            @Value("${ai.openai.api-key}") String apiKey,
            @Value("${ai.openai.model:" + DEFAULT_MODEL + "}") String model) {
        this.model = model;
        this.webClient = WebClient.builder()
                .baseUrl(OPENAI_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        log.info("OpenAIGenerationClient initialized with model: {}", model);
    }

    @Override
    public String generateFirstSentence(String selfStrength, String othersFeedback, String favoriteThing) {
        String systemPrompt = """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 분석가입니다.
                사용자의 온보딩 답변을 분석하여 "나는 ___한 사람이다" 형식의 한 문장을 생성합니다.

                생성 규칙:
                1. 반드시 "나는 " 으로 시작하고 "사람이다." 로 끝냅니다.
                2. 50자 이내로 간결하게 작성합니다.
                3. 세 가지 입력의 공통점이나 핵심을 추출합니다.
                4. 긍정적이고 자기 이해에 도움이 되는 문장으로 작성합니다.
                5. 추가 설명 없이 한 문장만 출력합니다.
                """;

        String userPrompt = """
                [사용자 입력]
                - 내가 생각하는 내 장점: %s
                - 남한테 자주 듣는 말: %s
                - 내가 좋아한다고 생각하는 것: %s
                """.formatted(selfStrength, othersFeedback, favoriteThing);

        OpenAIRequest request = new OpenAIRequest(
                model,
                List.of(
                        new Message("system", systemPrompt),
                        new Message("user", userPrompt)
                ),
                1024
        );

        try {
            OpenAIResponse response = webClient.post()
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(OpenAIResponse.class)
                    .timeout(TIMEOUT)
                    .block();

            if (response == null || response.choices() == null || response.choices().isEmpty()) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 응답이 비어있습니다.");
            }

            String generatedText = response.choices().get(0).message().content();
            log.info("OpenAI generated first sentence successfully");
            return generatedText.trim();

        } catch (WebClientResponseException e) {
            log.error("OpenAI API error: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED,
                    "OpenAI API 호출 실패: " + e.getStatusCode());
        } catch (Exception e) {
            log.error("OpenAI API unexpected error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED,
                    "OpenAI API 호출 중 오류 발생: " + e.getMessage());
        }
    }

    @Override
    public List<PatternDetection> detectPatterns(String text, Map<String, String> catalog) {
        OpenAIRequest request = new OpenAIRequest(
                model,
                List.of(new Message("user", PatternTagSupport.buildPrompt(text, catalog))),
                1024
        );

        OpenAIResponse response = webClient.post()
                .bodyValue(request)
                .retrieve()
                .bodyToMono(OpenAIResponse.class)
                .timeout(TIMEOUT)
                .block();

        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 응답이 비어있습니다.");
        }
        return PatternTagSupport.parse(response.choices().get(0).message().content(), catalog);
    }

    // OpenAI API Request/Response DTOs
    private record OpenAIRequest(
            String model,
            List<Message> messages,
            @JsonProperty("max_tokens") int maxTokens
    ) {}

    private record Message(String role, String content) {}

    private record OpenAIResponse(
            String id,
            String object,
            long created,
            String model,
            List<Choice> choices
    ) {}

    private record Choice(
            int index,
            Message message,
            @JsonProperty("finish_reason") String finishReason
    ) {}
}
