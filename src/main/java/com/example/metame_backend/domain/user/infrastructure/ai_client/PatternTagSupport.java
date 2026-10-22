package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 패턴 감지의 프롬프트 작성과 응답 파싱. LLM 공급자별 클라이언트가 공통으로 사용한다.
 */
final class PatternTagSupport {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private PatternTagSupport() {
    }

    static String buildPrompt(String text, Map<String, String> catalog) {
        String tagCatalog = catalog.entrySet().stream()
                .map(entry -> "- " + entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining("\n"));
        return """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 분석가입니다.
                사용자의 온보딩 답변을 읽고, 아래 패턴 목록 중 답변에서 드러나는 패턴을 찾습니다.

                [패턴 목록]
                %s

                [규칙]
                1. 목록에 있는 코드만 사용합니다.
                2. 패턴이 드러난 곳마다 한 건씩 씁니다. 같은 패턴이 두 번 드러나면 두 건을 씁니다.
                3. 각 건의 reason에는 그 패턴이 드러났다고 본 근거를 한 문장으로 씁니다.
                4. 답변에 가장 가까운 패턴을 최소 한 건은 반드시 씁니다.
                5. 추가 설명 없이 JSON object만 출력합니다.

                [사용자 답변]
                %s

                [출력 스키마]
                {"detections": [{"tag": "CODE", "reason": "근거 한 문장"}]}
                """.formatted(tagCatalog, text);
    }

    static List<PatternDetection> parse(String raw, Map<String, String> catalog) {
        try {
            JsonNode detections = OBJECT_MAPPER.readTree(stripCodeFence(raw)).path("detections");
            List<PatternDetection> result = new ArrayList<>();
            for (JsonNode detection : detections) {
                String tag = detection.path("tag").asText("");
                if (catalog.containsKey(tag)) {
                    result.add(new PatternDetection(tag, detection.path("reason").asText("").strip()));
                }
            }
            return result;
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "패턴 분석 응답을 해석할 수 없습니다.");
        }
    }

    private static String stripCodeFence(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "");
            trimmed = trimmed.replaceFirst("\\s*```$", "");
        }
        return trimmed.trim();
    }
}
