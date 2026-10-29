package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAIPort;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockObjectiveAIClient implements ObjectiveAIPort {

    // sources/mirror_monsters_seed.sql의 monster_code(=태그) 목록과 동일하게 유지.
    // 10개 MVP 몬스터(sources/Metame_기능명세서 "몬스터 뱃지 도감" 참고)만 다룸 — STEP2 몬스터는 시드에도 없음.
    private static final String TAG_CATALOG = """
            - EXTERNAL_BLAME (남탓 대마왕): 컨디션이 좋지 않을 때 외부 요인에 책임을 돌림
            - SELF_BLAME (자책러): 같은 실수를 반복해서 떠올리며 스스로를 비판함
            - OVERGENERALIZATION (돋보기): 한 번의 경험을 전체 상황으로 확대 해석함
            - CATASTROPHIZING (최악 시나리오 작가): 아직 일어나지 않은 부정적인 결과를 미리 상상함
            - EMOTION_SURGE (붐버): 특정 상황에서 감정이 빠르게 강해짐
            - EMOTION_SUPPRESSION (억제자): 감정을 표현하기보다 눌러두는 선택을 함
            - EMOTION_AVOIDANCE (회피 기술자): 불편한 감정을 피하려는 선택이 반복됨
            - PROCRASTINATION (미루기 견습생): 해야 할 일을 뒤로 미룸
            - VALIDATION_SEEKING (인정 구울): 타인의 평가에 영향을 받음
            - SELF_PATTERN_AWARENESS (사륜안): 자신의 행동 패턴을 인식하려는 시도를 함
            """;

    private final BedrockClaudeClient bedrockClaudeClient;
    private final ObjectMapper objectMapper;
    private final StubObjectiveAIClient fallback;
    private final BedrockFlowClient bedrockFlowClient;
    private final boolean objectiveMirrorFlowEnabled;
    private final String objectiveMirrorFlowId;
    private final String objectiveMirrorAliasId;

    public BedrockObjectiveAIClient(
            BedrockClaudeClient bedrockClaudeClient,
            ObjectMapper objectMapper,
            BedrockFlowClient bedrockFlowClient,
            @Value("${ai.bedrock.flow.objective-mirror.enabled:false}") boolean objectiveMirrorFlowEnabled,
            @Value("${ai.bedrock.flow.objective-mirror.flow-id:}") String objectiveMirrorFlowId,
            @Value("${ai.bedrock.flow.objective-mirror.alias-id:}") String objectiveMirrorAliasId) {
        this.bedrockClaudeClient = bedrockClaudeClient;
        this.objectMapper = objectMapper;
        this.bedrockFlowClient = bedrockFlowClient;
        this.objectiveMirrorFlowEnabled = objectiveMirrorFlowEnabled;
        this.objectiveMirrorFlowId = objectiveMirrorFlowId;
        this.objectiveMirrorAliasId = objectiveMirrorAliasId;
        this.fallback = new StubObjectiveAIClient();
    }

    @Override
    public ObjectiveAnalysisResult analyze(String originalEmotion) {
        try {
            // 원문을 그대로 분석한다. 비식별화는 사용하지 않는다 (사용자 결정, 2026-10-25)
            String raw = bedrockClaudeClient.invoke(
                    buildSystemPrompt() + "\n\n[분석할 사용자 기록]\n" + originalEmotion,
                    800
            );
            AnalysisPayload payload = objectMapper.readValue(stripCodeFence(raw), AnalysisPayload.class);
            Map<MonsterCode, Integer> tagOccurrences = new LinkedHashMap<>();
            if (payload.tagCounts() != null) {
                payload.tagCounts().forEach((tag, count) -> {
                    if (count == null || count <= 0) {
                        return;
                    }
                    try {
                        tagOccurrences.put(MonsterCode.valueOf(tag), count);
                    } catch (IllegalArgumentException e) {
                        log.warn("Bedrock returned unknown monster tag code: {}", tag);
                    }
                });
            }
            String objectiveFact = payload.objectiveFact() != null
                    ? payload.objectiveFact()
                    : originalEmotion;

            // 몬스터 태그는 위 분석 결과를 유지하고, 객관화 문장만 Haiku + Sonnet Flow 결과로 교체한다
            if (objectiveMirrorFlowEnabled) {
                objectiveFact = observeWithFlow(originalEmotion, objectiveFact);
            }
            return new ObjectiveAnalysisResult(objectiveFact, tagOccurrences);
        } catch (Exception e) {
            // Bedrock 분석 실패: stub으로 fallback
            log.warn("Bedrock objective analysis failed. Falling back to stub: {}", e.getMessage());
            return fallback.analyze(originalEmotion);
        }
    }

    private String observeWithFlow(String originalEmotion, String legacyObservation) {
        try {
            JsonNode flowResponse = bedrockFlowClient.invoke(
                    objectiveMirrorFlowId, objectiveMirrorAliasId, originalEmotion);
            String validation = flowResponse.path("validation").asText();
            JsonNode finalOutput = flowResponse.path("final_output");
            String observation = finalOutput.path("objective_observation").asText("").trim();

            if ((!validation.equals("PASS") && !validation.equals("FAIL"))
                    || observation.isBlank()
                    || !finalOutput.path("fact_preserved").asBoolean(false)
                    || !finalOutput.path("monster_mapping").isNull()) {
                throw new IllegalStateException("Invalid Objective Mirror Flow output");
            }
            log.info("Objective Mirror Flow completed: validation={}", validation);
            return observation;
        } catch (Exception e) {
            log.error("Objective Mirror Flow failed; using legacy observation", e);
            return legacyObservation;
        }
    }

    private String buildSystemPrompt() {
        return """
                당신은 사용자의 감정적인 원문 기록을 3인칭 관찰자 시점의 객관적 사실 문장으로 바꾸는 역할입니다.
                동시에 아래 정의된 인지/행동 패턴 태그 중 이번 텍스트에서 실제로 나타난 것이 몇 회 나타나는지 셉니다.

                작성 원칙:
                1. objective_fact는 평가나 조언 없이, 관찰 가능한 사실만 3인칭으로 서술합니다(1~2문장).
                2. tag_counts는 아래 목록의 코드만 키로 사용합니다. 나타나지 않은 코드는 포함하지 않거나 0으로 둡니다.
                3. 하나의 텍스트에서 같은 패턴이 여러 번 드러나면 그 횟수를 그대로 셉니다.
                4. JSON object만 출력합니다. 마크다운, 코드펜스, 설명 금지.

                [태그 목록]
                %s

                출력 스키마:
                {"objective_fact": "", "tag_counts": {"TAG_CODE": 0}}
                """.formatted(TAG_CATALOG);
    }

    private String stripCodeFence(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "");
            trimmed = trimmed.replaceFirst("\\s*```$", "");
        }
        return trimmed.trim();
    }

    private record AnalysisPayload(
            @JsonProperty("objective_fact") String objectiveFact,
            @JsonProperty("tag_counts") Map<String, Integer> tagCounts
    ) {}
}
