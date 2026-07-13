package com.example.metame_backend.domain.metacognition.infrastructure.ai_client;

import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionAIPort;
import com.example.metame_backend.domain.metacognition.application.service.MetacognitionRuleAnalyzer;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionLens;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "openai", matchIfMissing = true)
public class OpenAIMetacognitionAIClient implements MetacognitionAIPort {

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final MetacognitionRuleAnalyzer fallbackAnalyzer;
    private final String model;

    public OpenAIMetacognitionAIClient(
            @Value("${ai.openai.api-key}") String apiKey,
            @Value("${ai.openai.model:" + DEFAULT_MODEL + "}") String model,
            ObjectMapper objectMapper,
            MetacognitionRuleAnalyzer fallbackAnalyzer
    ) {
        this.model = model;
        this.objectMapper = objectMapper;
        this.fallbackAnalyzer = fallbackAnalyzer;
        this.webClient = WebClient.builder()
                .baseUrl(OPENAI_API_URL)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        log.info("OpenAIMetacognitionAIClient initialized with model: {}", model);
    }

    @Override
    public List<MetacognitionTag> analyze(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        try {
            String content = callOpenAI(buildSystemPrompt(), buildUserPrompt(text));
            return normalize(parse(content));
        } catch (Exception e) {
            log.warn("OpenAI metacognition tagging failed. Falling back to rule analyzer: {}", e.getMessage());
            return fallbackAnalyzer.analyze(text);
        }
    }

    private String callOpenAI(String systemPrompt, String userPrompt) {
        OpenAIRequest request = new OpenAIRequest(
                model,
                List.of(
                        new Message("system", systemPrompt),
                        new Message("user", userPrompt)
                ),
                1400,
                new ResponseFormat("json_object")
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
            return response.choices().get(0).message().content();
        } catch (WebClientResponseException e) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "OpenAI API 호출 실패: " + e.getStatusCode());
        }
    }

    private LlmTaggingResponse parse(String rawContent) throws JsonProcessingException {
        String json = stripCodeFence(rawContent);
        return objectMapper.readValue(json, LlmTaggingResponse.class);
    }

    private List<MetacognitionTag> normalize(LlmTaggingResponse response) {
        if (response == null || response.tags() == null || response.tags().isEmpty()) {
            return List.of();
        }

        List<MetacognitionTag> tags = new ArrayList<>();
        for (LlmTag tag : response.tags()) {
            MetacognitionLens lens = parseLens(tag.lens());
            if (lens == null) {
                continue;
            }
            int depth = Math.max(0, Math.min(3, tag.depth()));
            if (depth < 1) {
                continue;
            }

            double confidence = clamp(tag.llmConfidence(), 0.0, 1.0);
            double psychologicalScore = round(depth * lens.getImportanceWeight());
            double observedScore = round(psychologicalScore * lens.getReliabilityWeight());
            List<MetacognitionLens> conflictLenses = (tag.conflictLenses() != null ? tag.conflictLenses() : List.<String>of())
                    .stream()
                    .map(this::parseLens)
                    .filter(conflict -> conflict != null && conflict != lens)
                    .toList();

            tags.add(MetacognitionTag.builder()
                    .lens(lens)
                    .depth(depth)
                    .depthReason(blankToDefault(tag.depthReason(), "LLM이 기준서에 따라 렌즈와 depth를 판정했습니다."))
                    .evidenceSpans(nonEmpty(tag.evidenceSpans()))
                    .somaticTrigger(Boolean.TRUE.equals(tag.somaticTrigger()))
                    .conflictLenses(conflictLenses)
                    .tieBreakRule(tag.tieBreakRule())
                    .llmConfidence(round(confidence))
                    .calibratedConfidence(null)
                    .importanceWeight(lens.getImportanceWeight())
                    .reliabilityWeight(lens.getReliabilityWeight())
                    .psychologicalScore(psychologicalScore)
                    .observedScore(observedScore)
                    .needsHumanReview(lens.getReliabilityWeight() <= 0.5 || confidence < 0.7)
                    .build());
        }
        return deduplicateByLens(tags);
    }

    private List<MetacognitionTag> deduplicateByLens(List<MetacognitionTag> tags) {
        Map<MetacognitionLens, MetacognitionTag> byLens = new EnumMap<>(MetacognitionLens.class);
        for (MetacognitionTag tag : tags) {
            MetacognitionTag existing = byLens.get(tag.getLens());
            if (existing == null
                    || tag.getDepth() > existing.getDepth()
                    || (tag.getDepth() == existing.getDepth() && tag.getLlmConfidence() > existing.getLlmConfidence())) {
                byLens.put(tag.getLens(), tag);
            }
        }
        return byLens.values().stream()
                .sorted(Comparator.comparing(tag -> tag.getLens().ordinal()))
                .toList();
    }

    private String buildSystemPrompt() {
        return """
                당신은 MetaMe의 메타인지 렌즈 태깅 엔진입니다.
                사용자의 기록을 아래 기준서에 따라 분석해 JSON만 출력합니다.

                핵심 기준:
                - 메타인지 수준 = Depth(0~3) x Breadth(11 lenses)
                - Depth는 렌즈별로 독립 측정하며 4차 이상은 3으로 캡합니다.
                - Depth 3은 자기 해석 자체의 한계, 편향, 방어기제, 검증 필요성을 명시할 때만 부여합니다.
                - 진단명, 병명, 심리 장애 용어를 쓰지 않습니다.

                11 lenses:
                1. EMOTION: 감정이 판단에 개입한 정도 인식. 신체 신호는 somatic_trigger로만 표시.
                2. SOCIAL_COMPARISON: 타인과의 비교 자체를 자각.
                3. STRATEGY_REGULATION: 자기 상태 인식 후 행동/학습/판단 방식 수정.
                4. MOTIVATION: 표면적 이유와 진짜 원함 구분.
                5. VALUE_ALIGNMENT: 행동과 표방 가치관의 일치 여부.
                6. SYSTEM_ATTRIBUTION: 개인 탓과 구조/환경 탓 구분.
                7. EPISTEMIC_HUMILITY: 지식의 확실성 근거 점검, 판단 보류.
                8. FUTURE_PROJECTION: 현재 선택의 미래 결과 시뮬레이션.
                9. COUNTERFACTUAL: 다른 선택이었다면 어땠을지.
                10. SOCIAL_PERSPECTIVE: 타인 입장에서 자기 재조명.
                11. TIME_PATTERN: 과거 패턴과 현재 경험 연결.

                렌즈 우선순위:
                - MOTIVATION vs VALUE_ALIGNMENT: 가치/신념/원칙/부끄러움/후회/삶의 방향이면 VALUE_ALIGNMENT.
                - STRATEGY_REGULATION vs FUTURE_PROJECTION: 구체적 행동/방법 수정이면 STRATEGY_REGULATION.
                - SYSTEM_ATTRIBUTION vs SOCIAL_PERSPECTIVE: 구조/환경/제도 지목이면 SYSTEM_ATTRIBUTION.
                - TIME_PATTERN vs COUNTERFACTUAL: 반복/항상/매번/패턴이면 TIME_PATTERN, 가정형이면 COUNTERFACTUAL.
                - SOCIAL_COMPARISON vs SOCIAL_PERSPECTIVE: 우열/등수/순위면 SOCIAL_COMPARISON.

                출력 규칙:
                - JSON object만 출력합니다. 마크다운, 코드펜스, 설명 금지.
                - 같은 lens는 최대 1개만 출력하고 가장 높은 depth를 선택합니다.
                - 근거가 원문에 없으면 태그를 만들지 않습니다.
                - depth_reason은 왜 그 depth인지 짧게 씁니다.
                - evidence_spans는 원문에서 복사한 짧은 근거 문장 배열입니다.
                - llm_confidence는 0~1 숫자입니다.

                출력 스키마:
                {
                  "tags": [
                    {
                      "lens": "VALUE_ALIGNMENT",
                      "depth": 2,
                      "depth_reason": "표방 가치와 실제 행동의 불일치를 평가함",
                      "evidence_spans": ["원문 근거"],
                      "somatic_trigger": false,
                      "conflict_lenses": ["MOTIVATION"],
                      "tie_break_rule": "value_over_motivation",
                      "llm_confidence": 0.82
                    }
                  ]
                }
                """;
    }

    private String buildUserPrompt(String text) {
        return """
                [분석할 사용자 기록]
                %s
                """.formatted(text);
    }

    private MetacognitionLens parseLens(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return MetacognitionLens.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private List<String> nonEmpty(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .limit(5)
                .toList();
    }

    private String blankToDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private String stripCodeFence(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "");
            trimmed = trimmed.replaceFirst("\\s*```$", "");
        }
        return trimmed.trim();
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record OpenAIRequest(
            String model,
            List<Message> messages,
            @JsonProperty("max_tokens") int maxTokens,
            @JsonProperty("response_format") ResponseFormat responseFormat
    ) {}

    private record ResponseFormat(String type) {}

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

    private record LlmTaggingResponse(List<LlmTag> tags) {}

    private record LlmTag(
            String lens,
            int depth,
            @JsonProperty("depth_reason") String depthReason,
            @JsonProperty("evidence_spans") List<String> evidenceSpans,
            @JsonProperty("somatic_trigger") Boolean somaticTrigger,
            @JsonProperty("conflict_lenses") List<String> conflictLenses,
            @JsonProperty("tie_break_rule") String tieBreakRule,
            @JsonProperty("llm_confidence") double llmConfidence
    ) {}
}
