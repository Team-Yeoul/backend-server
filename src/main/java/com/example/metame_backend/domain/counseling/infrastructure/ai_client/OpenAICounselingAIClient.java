package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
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
import java.util.ArrayList;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle;

import java.util.List;

@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "openai", matchIfMissing = true)
public class OpenAICounselingAIClient implements CounselingAIPort {

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final String model;

    public OpenAICounselingAIClient(
            @Value("${ai.openai.api-key:}") String apiKey,
            @Value("${ai.openai.model:gpt-4o-mini}") String model) {
        this.model = model;
        this.webClient = WebClient.builder()
                .baseUrl(OPENAI_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
    }

    @Override
    public String generateReply(List<Turn> history, ConversationStyle style, List<String> memories) {
        List<Message> messages = new ArrayList<>();
        messages.add(new Message("system", CounselingPrompt.system(style, memories)));
        history.forEach(turn -> messages.add(
                new Message(turn.role() == ChatRole.USER ? "user" : "assistant", turn.content())));

        try {
            OpenAIResponse response = webClient.post()
                    .bodyValue(new OpenAIRequest(model, messages, CounselingPrompt.MAX_TOKENS))
                    .retrieve()
                    .bodyToMono(OpenAIResponse.class)
                    .timeout(TIMEOUT)
                    .block();
            if (response == null || response.choices() == null || response.choices().isEmpty()
                    || response.choices().get(0).message() == null) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 응답이 비어있습니다.");
            }
            return response.choices().get(0).message().content().trim();
        } catch (WebClientResponseException e) {
            // 오류 본문에는 요청에 담긴 대화 내용이 되풀이될 수 있으므로 남기지 않는다. 상태 코드만 남긴다.
            log.error("OpenAI counseling error: status={}", e.getStatusCode());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 호출 실패");
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("OpenAI counseling unexpected error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 호출 중 오류 발생");
        }
    }

    private record OpenAIRequest(String model, List<Message> messages, @JsonProperty("max_tokens") int maxTokens) {}

    private record Message(String role, String content) {}

    private record OpenAIResponse(List<Choice> choices) {}

    private record Choice(Message message) {}
}
