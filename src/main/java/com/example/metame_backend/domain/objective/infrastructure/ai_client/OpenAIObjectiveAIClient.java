package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAIPort;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "openai", matchIfMissing = true)
public class OpenAIObjectiveAIClient implements ObjectiveAIPort {

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final StubObjectiveAIClient fallback;
    private final String model;

    public OpenAIObjectiveAIClient(
            @Value("${ai.openai.api-key}") String apiKey,
            @Value("${ai.openai.model:" + DEFAULT_MODEL + "}") String model,
            ObjectMapper objectMapper
    ) {
        this.model = model;
        this.objectMapper = objectMapper;
        this.fallback = new StubObjectiveAIClient();
        this.webClient = WebClient.builder()
                .baseUrl(OPENAI_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        log.info("OpenAIObjectiveAIClient initialized with model: {}", model);
    }

    @Override
    public ObjectiveAnalysisResult analyze(String originalEmotion) {
        try {
            // 원문을 객관화 결과처럼 돌려주지 않는다. 검증을 통과하지 못하면 objectiveFact는 null (서비스가 실패로 응답)
            String raw = callOpenAI(ObjectiveAnalysisSupport.SYSTEM_PROMPT, originalEmotion);
            return ObjectiveAnalysisSupport.parse(raw, originalEmotion, objectMapper);
        } catch (Exception e) {
            // 태그는 Stub 키워드 집계로 대체하지만, Stub 문장('관찰된 사실: '+원문)은 객관화 결과로 쓰지 않는다
            log.warn("OpenAI objective analysis failed: {}", e.getClass().getSimpleName());
            return new ObjectiveAnalysisResult(null, fallback.analyze(originalEmotion).tagOccurrences());
        }
    }

    private String callOpenAI(String systemPrompt, String userText) {
        OpenAIRequest request = new OpenAIRequest(
                model,
                List.of(
                        new Message("system", systemPrompt),
                        new Message("user", userText)
                ),
                800,
                new ResponseFormat("json_object")
        );
        OpenAIResponse response = webClient.post()
                .bodyValue(request)
                .retrieve()
                .bodyToMono(OpenAIResponse.class)
                .timeout(TIMEOUT)
                .block();
        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new IllegalStateException("OpenAI objective analysis response is empty");
        }
        return response.choices().get(0).message().content();
    }

    private record OpenAIRequest(
            String model,
            List<Message> messages,
            @JsonProperty("max_tokens") int maxTokens,
            @JsonProperty("response_format") ResponseFormat responseFormat
    ) {}

    private record ResponseFormat(String type) {}

    private record Message(String role, String content) {}

    private record OpenAIResponse(String id, String object, long created, String model, List<Choice> choices) {}

    private record Choice(int index, Message message, @JsonProperty("finish_reason") String finishReason) {}
}
