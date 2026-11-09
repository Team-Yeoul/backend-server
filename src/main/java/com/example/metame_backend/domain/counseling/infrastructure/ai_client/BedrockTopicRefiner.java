package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.TopicRefinementPort;
import com.example.metame_backend.domain.counseling.application.port.out.TopicRefinementPort.Decision;
import com.example.metame_backend.domain.counseling.application.port.out.TopicRefinementPort.Subtopic;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** 흐름이 뚜렷이 다른 출현만 하위 주제로 나눈다 (명세 §37). 해석이 안 되면 나누지 않는다. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockTopicRefiner implements TopicRefinementPort {

    static final int MAX_TOKENS = 800;

    private static final ObjectMapper JSON = new ObjectMapper();

    private final BedrockClaudeClient bedrock;

    @Override
    public Decision refine(String parentTitle, List<String> occurrenceSummaries) {
        try {
            return parse(bedrock.invoke(prompt(parentTitle, occurrenceSummaries), MAX_TOKENS), occurrenceSummaries.size());
        } catch (RuntimeException e) {
            log.warn("Topic refinement failed, not splitting: {}", e.getMessage());
            return Decision.NO_SPLIT;
        }
    }

    static Decision parse(String raw, int occurrenceCount) {
        if (raw == null || raw.indexOf('{') < 0 || raw.lastIndexOf('}') < raw.indexOf('{')) {
            return Decision.NO_SPLIT;
        }
        try {
            JsonNode root = JSON.readTree(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1));
            if (!root.path("split").asBoolean(false)) {
                return Decision.NO_SPLIT;
            }
            List<Subtopic> subtopics = new ArrayList<>();
            for (JsonNode node : root.path("subtopics")) {
                String title = node.path("title").asText("").strip();
                List<Integer> indexes = new ArrayList<>();
                for (JsonNode index : node.path("occurrences")) {
                    if (index.isInt() && index.asInt() >= 0 && index.asInt() < occurrenceCount) {
                        indexes.add(index.asInt());
                    }
                }
                if (!title.isEmpty() && !indexes.isEmpty()) {
                    subtopics.add(new Subtopic(title, node.path("summary").asText("").strip(), indexes));
                }
            }
            return subtopics.size() < 2 ? Decision.NO_SPLIT : new Decision(true, subtopics);
        } catch (Exception e) {
            log.warn("Topic refinement answer unparseable, not splitting");
            return Decision.NO_SPLIT;
        }
    }

    static String prompt(String parentTitle, List<String> occurrenceSummaries) {
        StringBuilder listed = new StringBuilder();
        for (int i = 0; i < occurrenceSummaries.size(); i++) {
            listed.append(i).append(": ").append(occurrenceSummaries.get(i)).append('\n');
        }
        return """
                아래는 사용자의 주제 '%s'가 여러 대화에 나타난 내용입니다(번호: 내용).
                나눠야 할 만큼 흐름이 뚜렷이 다른 부분이 있는지 판단하세요.
                - 상황, 원인, 결과, 대응 방식이 서로 다른 흐름이 둘 이상 분명할 때만 나눕니다.
                - 내용이 많아도 흐름이 비슷하면 나누지 마세요.
                - 나누면 각 하위 주제가 어떤 번호의 내용을 맡는지 적으세요.

                다음 JSON 한 줄로만 답하세요.
                나누지 않을 때: {"split": false}
                나눌 때: {"split": true, "subtopics": [{"title": "...", "summary": "...", "occurrences": [0, 2]}]}

                %s
                """.formatted(parentTitle, listed);
    }
}
