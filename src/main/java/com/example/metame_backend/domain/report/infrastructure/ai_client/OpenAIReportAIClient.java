package com.example.metame_backend.domain.report.infrastructure.ai_client;

import com.example.metame_backend.domain.report.application.port.out.ReportAIPort;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.type.TypeReference;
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
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "openai", matchIfMissing = true)
public class OpenAIReportAIClient implements ReportAIPort {

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String model;

    public OpenAIReportAIClient(
            @Value("${ai.openai.api-key}") String apiKey,
            @Value("${ai.openai.model:" + DEFAULT_MODEL + "}") String model,
            ObjectMapper objectMapper
    ) {
        this.model = model;
        this.objectMapper = objectMapper;
        this.webClient = WebClient.builder()
                .baseUrl(OPENAI_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        log.info("OpenAIReportAIClient initialized with model: {}", model);
    }

    @Override
    public Map<String, Object> generateReportContent(
            ReportType reportType,
            LocalDate periodStart,
            LocalDate periodEnd,
            Map<String, Object> periodSummaryComputed,
            Map<String, Object> objectiveCatalog
    ) {
        // 실패는 그대로 전파한다. 대체 콘텐츠(stub)를 저장하면 같은 기간의 재생성이 막히므로 저장 단계까지 가지 않아야 한다.
        try {
            String raw = callOpenAI(buildSystemPrompt(), buildUserPrompt(
                    reportType, periodStart, periodEnd, periodSummaryComputed, objectiveCatalog));
            Map<String, Object> content = objectMapper.readValue(
                    stripCodeFence(raw),
                    new TypeReference<>() {}
            );
            return normalize(content, reportType, periodStart, periodEnd, periodSummaryComputed, objectiveCatalog);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            // 메시지에는 프롬프트나 응답 조각이 들어갈 수 있어 예외 종류만 남긴다
            log.warn("OpenAI report generation failed: errorKind={}", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "리포트 생성에 실패했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    private String callOpenAI(String systemPrompt, String userPrompt) {
        OpenAIRequest request = new OpenAIRequest(
                model,
                List.of(
                        new Message("system", systemPrompt),
                        new Message("user", userPrompt)
                ),
                1800,
                new ResponseFormat("json_object")
        );
        OpenAIResponse response = webClient.post()
                .bodyValue(request)
                .retrieve()
                .bodyToMono(OpenAIResponse.class)
                .timeout(TIMEOUT)
                .block();
        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new IllegalStateException("OpenAI report response is empty");
        }
        Choice choice = response.choices().get(0);
        // max_tokens에 걸려 JSON이 잘리면 파싱은 되더라도 내용이 불완전하므로 실패로 처리한다
        if ("length".equals(choice.finishReason())) {
            throw new IllegalStateException("OpenAI report response was truncated (finish_reason=length)");
        }
        return choice.message().content();
    }

    private Map<String, Object> normalize(
            Map<String, Object> content,
            ReportType reportType,
            LocalDate periodStart,
            LocalDate periodEnd,
            Map<String, Object> periodSummaryComputed,
            Map<String, Object> objectiveCatalog
    ) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("version", 1);
        normalized.put("period_summary", periodSummaryComputed);
        normalized.put("cumulative_state", content.getOrDefault("cumulative_state", Map.of()));
        normalized.put("comparison", content.getOrDefault("comparison", Map.of()));
        normalized.put("narrative", content.getOrDefault("narrative", Map.of(
                "headline", "자기이해 리포트",
                "body", "이번 기간 기록에서 관찰된 흐름을 정리했습니다."
        )));
        normalized.put("objective_catalog", objectiveCatalog);
        normalized.put("generated_by", "openai-report-ai");
        normalized.put("report_type", reportType.name());
        normalized.put("period_start", periodStart.toString());
        normalized.put("period_end", periodEnd.toString());
        return normalized;
    }

    private String buildSystemPrompt() {
        return """
                당신은 사용자의 자기 이해를 돕는 리포트 작성자입니다.
                사용자를 평가하거나 훈계하지 않습니다. 관찰된 사실을 보여주고, 사용자가 스스로 발견하게 합니다.

                작성 원칙:
                1. 숫자는 입력 집계값을 그대로 사용합니다. 직접 계산하거나 추정하지 않습니다.
                2. 모든 해석에는 근거가 되는 기록 또는 집계가 있어야 합니다.
                3. "당신은 ~한 사람입니다" 대신 "이번 기간 기록에서는 ~한 모습이 보였습니다"처럼 관찰 서술로 씁니다.
                4. 부정적 패턴은 결함이 아니라 발견으로 다룹니다.
                5. 진단명, 병명, 심리 장애 용어를 사용하지 않습니다.
                6. headline은 20자 이내, body는 3~5문단입니다.
                7. JSON object만 출력합니다. 마크다운, 코드펜스, 설명 금지.

                출력 스키마:
                {
                  "version": 1,
                  "period_summary": {},
                  "cumulative_state": {},
                  "comparison": {
                    "vs_previous": {"accuracy_delta": 0.0, "record_count_delta": 0, "new_monsters": []},
                    "vs_origin": {"first_sentence": "", "now_summary": "", "accuracy_delta": 0.0}
                  },
                  "narrative": {"headline": "", "body": ""}
                }
                """;
    }

    private String buildUserPrompt(
            ReportType reportType,
            LocalDate periodStart,
            LocalDate periodEnd,
            Map<String, Object> periodSummaryComputed,
            Map<String, Object> objectiveCatalog
    ) throws Exception {
        return """
                [이번 기간]
                - 유형: %s
                - 기간: %s ~ %s

                [집계값: 코드가 확정한 값이며 그대로 사용]
                %s

                [객관화 도감 후보]
                %s
                """.formatted(
                reportType.name(),
                periodStart,
                periodEnd,
                objectMapper.writeValueAsString(periodSummaryComputed),
                objectMapper.writeValueAsString(objectiveCatalog)
        );
    }

    private String stripCodeFence(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "");
            trimmed = trimmed.replaceFirst("\\s*```$", "");
        }
        return trimmed.trim();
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
