package com.example.metame_backend.domain.diary.infrastructure.ai_client;

import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.QuestionType;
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

/**
 * OpenAI GPT 기반 다이어리 AI 클라이언트.
 * 환경변수 {@code AI_PROVIDER=openai}가 설정되면 활성화된다.
 */
@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "openai")
public class OpenAIDiaryAIClient implements DiaryAIPort {

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final String model;

    public OpenAIDiaryAIClient(
            @Value("${ai.openai.api-key}") String apiKey,
            @Value("${ai.openai.model:" + DEFAULT_MODEL + "}") String model) {
        this.model = model;
        this.webClient = WebClient.builder()
                .baseUrl(OPENAI_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        log.info("OpenAIDiaryAIClient initialized with model: {}", model);
    }

    @Override
    public String generateDailyQuestion(QuestionType questionType, String userContext) {
        String axis = switch (questionType) {
            case TIME_CONTEXT -> "시간 맥락 (어제·이번 주 기록 참조, 변화 탐색)";
            case GROWTH_CONTEXT -> "성장 맥락 (메타인지 트리거 결과 연동, 이해도·실력 탐색)";
            case DISCOVERY_CONTEXT -> "발견 맥락 (흥미 키워드·감정 패턴 누적, 나다움 탐색)";
        };
        String system = """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 코치입니다.
                아래 축을 기반으로 오늘의 질문 하나를 생성해주세요.
                규칙: 질문 형태로 한 문장, 자기 성찰 유도, 질문만 출력.
                """;
        String user = "[질문 축] %s\n[사용자 맥락] %s"
                .formatted(axis, userContext != null ? userContext : "첫 번째 기록입니다.");
        return callOpenAI(system, user);
    }

    @Override
    public String generateTailQuestion(String parentQuestionText, String userAnswer) {
        String system = """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 코치입니다.
                사용자의 답변을 바탕으로 더 깊은 자기 이해를 유도하는 후속 질문 하나를 생성합니다.
                규칙: 왜/어떻게를 포함한 사고 탐색, 한 문장 질문만 출력.
                """;
        String user = "[원본 질문] %s\n[사용자 답변] %s".formatted(parentQuestionText, userAnswer);
        return callOpenAI(system, user);
    }

    @Override
    public String generateMetacogInsight(MetacogTrigger trigger) {
        if (!trigger.hasActualResult()) return "아직 실제 결과가 입력되지 않았습니다.";
        String system = """
                당신은 메타인지 분석 AI입니다.
                사용자의 예측과 실제 결과를 비교 분석해 100자 이내 핵심 인사이트 한 문장을 작성합니다.
                긍정적이거나 성찰을 유도하는 방향, 한 문장만 출력.
                """;
        String user = """
                [영역] %s
                [예측] 점수: %.1f, 시간: %.1f분, 만족도: %.1f
                [실제] 점수: %.1f, 시간: %.1f분, 만족도: %.1f
                [편차] 점수MAE: %.1f, 시간MAE: %.1f, 만족도MAE: %.1f
                """.formatted(
                trigger.getDomain(),
                trigger.getPredictedScore(), trigger.getPredictedTimeMin(), trigger.getPredictedSatisfaction(),
                trigger.getActualScore(), trigger.getActualTimeMin(), trigger.getActualSatisfaction(),
                trigger.getMaeScore(), trigger.getMaeTime(), trigger.getMaeSatisfaction()
        );
        return callOpenAI(system, user);
    }

    @Override
    public double calculateBettingErrorMargin(MetacogTrigger trigger) {
        return trigger.getAverageMae();
    }

    private String callOpenAI(String systemPrompt, String userPrompt) {
        OpenAIRequest request = new OpenAIRequest(
                model,
                List.of(
                        new Message("system", systemPrompt),
                        new Message("user", userPrompt)
                ),
                512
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
            return response.choices().get(0).message().content().trim();
        } catch (WebClientResponseException e) {
            log.error("OpenAI API error: status={}", e.getStatusCode());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 호출 실패: " + e.getStatusCode());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("OpenAI API unexpected error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 호출 중 오류 발생: " + e.getMessage());
        }
    }

    private record OpenAIRequest(
            String model,
            List<Message> messages,
            @JsonProperty("max_tokens") int maxTokens
    ) {}

    private record Message(String role, String content) {}

    private record OpenAIResponse(
            String id, String object, long created, String model,
            List<Choice> choices
    ) {}

    private record Choice(
            int index,
            Message message,
            @JsonProperty("finish_reason") String finishReason
    ) {}
}
