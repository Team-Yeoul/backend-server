package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationJudgePort;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelationType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** 두 브랜치의 발췌를 Sonnet으로 비교한다. 해석이 안 되면 관계 없음으로 둔다. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockBranchRelationJudge implements BranchRelationJudgePort {

    static final int MAX_TOKENS = 300;

    private static final ObjectMapper JSON = new ObjectMapper();

    private final BedrockClaudeClient bedrock;

    @Override
    public Judgment judge(String topicTitle, String excerptA, String excerptB) {
        try {
            return parse(bedrock.invoke(prompt(topicTitle, excerptA, excerptB), MAX_TOKENS));
        } catch (RuntimeException e) {
            log.warn("Branch relation judgment failed: {}", e.getMessage());
            return Judgment.NONE;
        }
    }

    static Judgment parse(String raw) {
        if (raw == null || raw.indexOf('{') < 0 || raw.lastIndexOf('}') < raw.indexOf('{')) {
            return Judgment.NONE;
        }
        try {
            JsonNode root = JSON.readTree(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1));
            BranchRelationType type = BranchRelationType.valueOf(
                    root.path("relation").asText("NONE").strip().toUpperCase(Locale.ROOT));
            double confidence = Math.max(0, Math.min(1, root.path("confidence").asDouble(0)));
            return new Judgment(type, confidence, root.path("summary").asText("").strip());
        } catch (Exception e) {
            return Judgment.NONE;
        }
    }

    static String prompt(String topicTitle, String excerptA, String excerptB) {
        return """
                같은 주제('%s')를 다룬 두 대화 경로의 발화입니다. 두 경로의 관계를 하나로 고르세요.
                AMBIVALENCE: 같은 대상에 대해 서로 상충하는 감정이나 생각이 함께 있음
                UNCERTAINTY: 한쪽 또는 양쪽이 확신 없이 탐색함
                CHANGE: 한 경로가 다른 경로 이후에 생각이나 상황이 바뀐 것으로 보임
                ALTERNATIVE_PERSPECTIVE: 같은 문제를 다른 관점에서 본 것
                EXPLORATORY: 단순히 주제를 넓혀 탐색함 (관계로 보지 않음)
                NONE: 관계가 분명하지 않음

                다음 JSON 한 줄로만 답하세요: {"relation": "...", "confidence": 0.0~1.0, "summary": "한 문장"}

                [경로 A]
                %s

                [경로 B]
                %s
                """.formatted(topicTitle, excerptA, excerptB);
    }
}
