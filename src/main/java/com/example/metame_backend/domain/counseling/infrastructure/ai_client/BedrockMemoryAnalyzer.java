package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort;
import com.example.metame_backend.domain.counseling.domain.analysis.EvidencePolarity;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 배치 대화를 Bedrock(서울 리전 모델)으로 분석해 주제·인사이트·관계 후보를 뽑는다.
 * 잘못된 항목(모르는 종류, 범위 밖 인덱스)은 그 항목만 버린다. JSON 자체가 깨지면 실패로 던져서 배치가 재시도되게 한다.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.memory.analysis.enabled", havingValue = "true")
public class BedrockMemoryAnalyzer implements MemoryAnalyzerPort {

    static final int MAX_TOKENS = 3000;

    private final BedrockClaudeClient bedrock;
    private final ObjectMapper objectMapper;

    @Override
    public AnalysisResult analyze(List<AnalyzedMessage> messages) {
        if (messages.isEmpty()) {
            return AnalysisResult.empty();
        }
        // 참고: Sonnet 5는 temperature 파라미터를 받지 않는다(400 deprecated). 재현성은 인용 검증으로 확보한다.
        String raw = bedrock.invoke(MemoryAnalysisPrompt.build(messages), MAX_TOKENS);
        return parse(raw, messages);
    }

    /** 구조만 검사하는 파싱 (인용 검증 없음). */
    AnalysisResult parse(String raw, int messageCount) {
        return parseWith(raw, null, messageCount);
    }

    /** 모델 응답을 후보로 바꾼다. 인사이트는 사용자 발화에서 그대로 옮긴 인용이 있어야 한다 (§27 근거). */
    AnalysisResult parse(String raw, List<AnalyzedMessage> messages) {
        return parseWith(raw, messages, messages.size());
    }

    private AnalysisResult parseWith(String raw, List<AnalyzedMessage> messages, int messageCount) {
        JsonNode root;
        try {
            root = objectMapper.readTree(stripCodeFence(raw));
        } catch (Exception e) {
            // 모델 응답에는 사용자 발화가 그대로 들어 있을 수 있으므로 예외 메시지에 넣지 않고 길이만 남긴다
            throw new IllegalStateException("기억 분석 응답이 JSON이 아닙니다. 길이=" + lengthOf(raw), e);
        }
        if (root == null || !root.isObject()) {
            throw new IllegalStateException("기억 분석 응답의 최상위가 객체가 아닙니다.");
        }
        return new AnalysisResult(parseTopics(root.path("topics"), messageCount),
                parseInsights(root.path("insights"), messageCount, messages),
                parseRelations(root.path("relations")),
                summaryOf(text(root, "summary")));
    }

    // 예외 메시지에는 응답 내용 대신 길이만 넣는다
    static int lengthOf(String raw) {
        return raw == null ? 0 : raw.length();
    }

    // 배치 요약은 길이를 제한한다. 긴 응답이 DB 열을 채우지 않도록 한다.
    static String summaryOf(String raw) {
        String text = raw == null ? "" : raw.strip();
        return text.length() > 500 ? text.substring(0, 500) : text;
    }

    private List<TopicCandidate> parseTopics(JsonNode array, int messageCount) {
        List<TopicCandidate> topics = new ArrayList<>();
        for (JsonNode node : array) {
            String title = text(node, "title");
            if (title.isBlank()) {
                continue;
            }
            List<Integer> indexes = new ArrayList<>();
            for (JsonNode index : node.path("messageIndexes")) {
                if (index.isInt() && index.asInt() >= 0 && index.asInt() < messageCount) {
                    indexes.add(index.asInt());
                }
            }
            topics.add(new TopicCandidate(title, text(node, "summary"), indexes));
        }
        return topics;
    }

    private List<InsightCandidate> parseInsights(JsonNode array, int messageCount, List<AnalyzedMessage> messages) {
        List<InsightCandidate> insights = new ArrayList<>();
        for (JsonNode node : array) {
            InsightType type = enumOrNull(InsightType.class, text(node, "type"));
            EvidencePolarity polarity = enumOrNull(EvidencePolarity.class, text(node, "polarity"));
            String content = text(node, "content");
            JsonNode index = node.path("messageIndex");
            if (type == null || polarity == null || content.isBlank()
                    || !index.isInt() || index.asInt() < 0 || index.asInt() >= messageCount) {
                continue;
            }
            // 인용 검증: 인용이 해당 사용자 발화에 실제로 있어야 근거로 인정한다 (추측 인사이트 차단)
            if (messages != null && !isGrounded(text(node, "quote"), messages.get(index.asInt()))) {
                continue;
            }
            insights.add(new InsightCandidate(type, content, polarity, clamp01(node.path("explicitness").asDouble(0)),
                    index.asInt()));
        }
        return keepOnePerUtterance(insights);
    }

    // 프롬프트 규칙 3: 한 발화에서는 인사이트를 최대 1개만 만든다. 모델이 어기면 명시성이 가장 높은 것만 남긴다(같으면 먼저 나온 것).
    static List<InsightCandidate> keepOnePerUtterance(List<InsightCandidate> candidates) {
        Map<Integer, InsightCandidate> best = new LinkedHashMap<>();
        for (InsightCandidate candidate : candidates) {
            best.merge(candidate.messageIndex(), candidate,
                    (kept, challenger) -> challenger.explicitness() > kept.explicitness() ? challenger : kept);
        }
        return new ArrayList<>(best.values());
    }

    static boolean isGrounded(String quote, AnalyzedMessage message) {
        if (quote.isBlank() || !message.fromUser()) {
            return false;
        }
        return normalizeSpaces(message.content()).contains(normalizeSpaces(quote));
    }

    private static String normalizeSpaces(String value) {
        return value.strip().replaceAll("\\s+", " ");
    }

    private List<RelationCandidate> parseRelations(JsonNode array) {
        List<RelationCandidate> relations = new ArrayList<>();
        for (JsonNode node : array) {
            RelationType type = enumOrNull(RelationType.class, text(node, "type"));
            String from = text(node, "fromTitle");
            String to = text(node, "toTitle");
            if (type == null || from.isBlank() || to.isBlank()) {
                continue;
            }
            relations.add(new RelationCandidate(from, to, type, clamp01(node.path("confidence").asDouble(0)),
                    text(node, "summary")));
        }
        return relations;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isTextual() ? value.asText().strip() : "";
    }

    private static <E extends Enum<E>> E enumOrNull(Class<E> type, String name) {
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals(name)) {
                return constant;
            }
        }
        return null;
    }

    private static double clamp01(double value) {
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(1, value));
    }

    /**
     * 모델이 JSON 앞뒤에 설명이나 코드 펜스를 붙여도 객체 본문만 꺼낸다.
     * 첫 여는 중괄호부터 마지막 닫는 중괄호까지를 쓴다. 중괄호가 없으면 원문을 그대로 넘겨 파싱 실패로 처리한다.
     */
    static String stripCodeFence(String raw) {
        String trimmed = raw == null ? "" : raw.strip();
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }
}
