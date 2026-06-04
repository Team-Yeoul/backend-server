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

@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "claude")
public class ClaudeDiaryAIClient implements DiaryAIPort {

    private static final String CLAUDE_API_URL = "https://api.anthropic.com/v1/messages";
    private static final String CLAUDE_VERSION = "2023-06-01";
    private static final String DEFAULT_MODEL = "claude-sonnet-4-20250514";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final String model;

    public ClaudeDiaryAIClient(
            @Value("${ai.claude.api-key}") String apiKey,
            @Value("${ai.claude.model:" + DEFAULT_MODEL + "}") String model) {
        this.model = model;
        this.webClient = WebClient.builder()
                .baseUrl(CLAUDE_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("x-api-key", apiKey)
                .defaultHeader("anthropic-version", CLAUDE_VERSION)
                .build();
    }

    @Override
    public String generateDailyQuestion(QuestionType questionType, String userContext) {
        String prompt = buildQuestionPrompt(questionType, userContext);
        return callClaude(prompt);
    }

    @Override
    public String generateTailQuestion(String parentQuestionText, String userAnswer) {
        String prompt = """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 코치입니다.
                사용자의 답변을 바탕으로 더 깊은 자기 이해를 유도하는 후속 질문 하나를 생성해주세요.

                [원본 질문]
                %s

                [사용자 답변]
                %s

                [규칙]
                1. 반드시 질문 형태로, 한 문장으로 작성합니다.
                2. "왜"를 포함하거나, 사고 과정을 탐색하도록 유도합니다.
                3. 추가 설명 없이 질문 한 문장만 출력합니다.
                """.formatted(parentQuestionText, userAnswer);
        return callClaude(prompt);
    }

    @Override
    public String generateMetacogInsight(MetacogTrigger trigger) {
        if (!trigger.hasActualResult()) return "아직 실제 결과가 입력되지 않았습니다.";
        String prompt = """
                당신은 메타인지 분석 AI입니다. 사용자의 예측과 실제 결과를 비교 분석해주세요.

                [영역] %s
                [예측] 점수: %.1f, 시간: %.1f분, 만족도: %.1f
                [실제] 점수: %.1f, 시간: %.1f분, 만족도: %.1f
                [편차] 점수MAE: %.1f, 시간MAE: %.1f, 만족도MAE: %.1f

                [규칙]
                1. 100자 이내로 핵심 인사이트 한 문장을 작성합니다.
                2. 긍정적이거나 성찰을 유도하는 방향으로 작성합니다.
                3. 추가 설명 없이 한 문장만 출력합니다.
                """.formatted(
                trigger.getDomain(),
                trigger.getPredictedScore(), trigger.getPredictedTimeMin(), trigger.getPredictedSatisfaction(),
                trigger.getActualScore(), trigger.getActualTimeMin(), trigger.getActualSatisfaction(),
                trigger.getMaeScore(), trigger.getMaeTime(), trigger.getMaeSatisfaction()
        );
        return callClaude(prompt);
    }

    @Override
    public double calculateBettingErrorMargin(MetacogTrigger trigger) {
        return trigger.getAverageMae();
    }

    private String buildQuestionPrompt(QuestionType questionType, String userContext) {
        String axis = switch (questionType) {
            case TIME_CONTEXT -> "시간 맥락 (어제·이번 주 기록 참조, 변화 탐색)";
            case GROWTH_CONTEXT -> "성장 맥락 (메타인지 트리거 결과 연동, 이해도·실력 탐색)";
            case DISCOVERY_CONTEXT -> "발견 맥락 (흥미 키워드·감정 패턴 누적, 나다움 탐색)";
        };
        return """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 코치입니다.
                아래 축을 기반으로 오늘의 질문 하나를 생성해주세요.

                [질문 축] %s
                [사용자 맥락] %s

                [규칙]
                1. 질문 형태로, 한 문장으로 작성합니다.
                2. 사용자가 자기 자신을 돌아볼 수 있도록 유도합니다.
                3. 추가 설명 없이 질문 한 문장만 출력합니다.
                """.formatted(axis, userContext != null ? userContext : "첫 번째 기록입니다.");
    }

    private String callClaude(String prompt) {
        ClaudeRequest request = new ClaudeRequest(
                model, 512,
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
            return response.content().get(0).text().trim();
        } catch (WebClientResponseException e) {
            log.error("Claude API error: status={}", e.getStatusCode());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "Claude API 호출 실패: " + e.getStatusCode());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Claude API unexpected error", e);
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "Claude API 호출 중 오류 발생: " + e.getMessage());
        }
    }

    private record ClaudeRequest(
            String model,
            @JsonProperty("max_tokens") int maxTokens,
            List<Message> messages
    ) {}

    private record Message(String role, String content) {}

    private record ClaudeResponse(
            String id, String type, String role,
            List<ContentBlock> content, String model,
            @JsonProperty("stop_reason") String stopReason
    ) {}

    private record ContentBlock(String type, String text) {}
}
