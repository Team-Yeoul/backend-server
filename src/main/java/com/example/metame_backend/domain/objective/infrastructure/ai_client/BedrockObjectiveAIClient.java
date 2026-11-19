package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAIPort;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockObjectiveAIClient implements ObjectiveAIPort {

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

    /**
     * 객관화 문장은 Flow(활성화 시) → Claude 순으로 쓰고, 몬스터 태그는 Claude → Stub 키워드 집계 순으로 쓴다.
     * Flow 출력에는 태그가 없으므로(monster_mapping은 null이어야 함) 태그 판정을 위해 Claude 호출은 항상 필요하다.
     * 쓸 수 있는 객관화 문장이 없으면 objectiveFact를 null로 돌려준다. 원문을 객관화 결과처럼 돌려주지 않는다.
     */
    @Override
    public ObjectiveAnalysisResult analyze(String originalEmotion) {
        String flowObservation = objectiveMirrorFlowEnabled ? observeWithFlow(originalEmotion) : null;
        ObjectiveAnalysisResult claude = analyzeWithClaude(originalEmotion);

        String objectiveFact = flowObservation != null ? flowObservation
                : claude != null ? claude.objectiveFact() : null;
        Map<MonsterCode, Integer> tagOccurrences = claude != null
                ? claude.tagOccurrences()
                : fallback.analyze(originalEmotion).tagOccurrences();
        return new ObjectiveAnalysisResult(objectiveFact, tagOccurrences);
    }

    // 실패하면 null. objectiveFact는 사실 검증을 통과한 경우에만 채운다
    private ObjectiveAnalysisResult analyzeWithClaude(String originalEmotion) {
        try {
            // 원문을 그대로 분석한다. 비식별화는 사용하지 않는다 (사용자 결정, 2026-10-25)
            String raw = bedrockClaudeClient.invoke(
                    ObjectiveAnalysisSupport.SYSTEM_PROMPT + "\n\n[분석할 사용자 기록]\n" + originalEmotion,
                    800
            );
            return ObjectiveAnalysisSupport.parse(raw, originalEmotion, objectMapper);
        } catch (Exception e) {
            log.warn("Bedrock objective analysis failed: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    // 검증을 통과한 Flow 관찰 문장, 실패하면 null
    private String observeWithFlow(String originalEmotion) {
        try {
            JsonNode flowResponse = bedrockFlowClient.invoke(
                    objectiveMirrorFlowId, objectiveMirrorAliasId, originalEmotion);
            String validation = flowResponse.path("validation").asText();
            if (!validation.equals("PASS") && !validation.equals("FAIL")) {
                throw new InvalidFlowOutputException("unknown validation");
            }
            JsonNode finalOutput = flowResponse.path("final_output");
            // FAIL이면 Sonnet이 고친 결과(corrected_output)가 최종 결과여야 한다
            if (validation.equals("FAIL") && !finalOutput.equals(flowResponse.path("corrected_output"))) {
                throw new InvalidFlowOutputException("final_output does not match corrected_output");
            }
            String observation = finalOutput.path("objective_observation").asText("").trim();
            if (observation.isBlank()) {
                throw new InvalidFlowOutputException("objective_observation missing");
            }
            if (!finalOutput.path("fact_preserved").asBoolean(false)) {
                throw new InvalidFlowOutputException("fact_preserved is not true");
            }
            // Flow는 몬스터를 판정하지 않는다는 계약: 키가 있고 값이 null이어야 한다. 누락과 값 있음을 구분해 기록한다
            JsonNode monsterMapping = finalOutput.path("monster_mapping");
            if (monsterMapping.isMissingNode()) {
                throw new InvalidFlowOutputException("monster_mapping missing");
            }
            if (!monsterMapping.isNull()) {
                throw new InvalidFlowOutputException("monster_mapping is not null");
            }
            // fact_preserved=true는 모델의 자기 판단이므로 백엔드가 확인할 수 있는 위험은 따로 검사한다
            var violation = ObjectiveFactGuard.violation(originalEmotion, observation);
            if (violation.isPresent()) {
                throw new InvalidFlowOutputException("fact guard: " + violation.get());
            }
            log.info("Objective Mirror Flow completed: validation={}", validation);
            return observation;
        } catch (InvalidFlowOutputException e) {
            log.warn("Objective Mirror Flow output rejected: reason={}", e.getMessage());
            return null;
        } catch (Exception e) {
            // 예외 메시지에 모델 출력이 섞일 수 있어 종류만 남긴다
            log.warn("Objective Mirror Flow failed: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    // 메시지는 고정된 검증 사유만 담는다
    private static class InvalidFlowOutputException extends RuntimeException {
        InvalidFlowOutputException(String reason) {
            super(reason);
        }
    }
}
