package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.QueryTypePort;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 로컬 인코더 역할: 가장 싼 Bedrock Haiku로 질문 유형을 판단한다 (명세 §48).
 * 응답을 해석하지 못하면 규칙 분류로 대체한다. 응답 지연은 호출 한 번 분이다.
 */
@Slf4j
@Component
@Primary
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class ModelQueryTypeClassifier implements QueryTypePort {

    static final int MAX_TOKENS = 60;

    private final BedrockClaudeClient bedrock;
    private final RuleQueryTypeClassifier fallback;
    private final String modelId;

    public ModelQueryTypeClassifier(BedrockClaudeClient bedrock, RuleQueryTypeClassifier fallback,
                                    @Value("${ai.encoder.model-id:anthropic.claude-3-haiku-20240307-v1:0}") String modelId) {
        this.bedrock = bedrock;
        this.fallback = fallback;
        this.modelId = modelId;
    }

    @Override
    public QueryType classify(String query) {
        if (query == null || query.isBlank()) {
            return QueryType.OPEN_CONVERSATION;
        }
        try {
            QueryType parsed = parse(bedrock.invoke(prompt(query), MAX_TOKENS, modelId));
            if (parsed != null) {
                return parsed;
            }
            log.warn("Query type unparseable, using rules");
        } catch (RuntimeException e) {
            log.warn("Query type model call failed, using rules: {}", e.getMessage());
        }
        return fallback.classify(query);
    }

    // 응답 안에서 유형 이름을 찾는다. 없으면 null이다.
    static QueryType parse(String raw) {
        if (raw == null) {
            return null;
        }
        String upper = raw.toUpperCase(Locale.ROOT);
        for (QueryType type : QueryType.values()) {
            if (upper.contains(type.name())) {
                return type;
            }
        }
        return null;
    }

    static String prompt(String query) {
        return """
                다음 사용자 문장의 질문 유형을 아래 중 하나로 고르세요. 한 줄로만 답하세요.
                OPEN_CONVERSATION: 일반적인 대화
                SELF_UNDERSTANDING: 자신이 어떤 사람인지 묻거나 말함
                CURRENT_STATE: 지금의 상태나 요즘 상황에 대해 말함
                EXACT_RECALL: 과거에 말한 내용을 기억해 달라고 함
                RELATION_REASONING: 원인이나 이유를 묻거나 관계를 말함

                문장: %s
                """.formatted(query);
    }
}
