package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 객관화 분석(객관화 문장 + 몬스터 태그 집계) 프롬프트와 응답 해석. Bedrock Claude·OpenAI 클라이언트가 같은 규칙을 쓴다.
 */
@Slf4j
final class ObjectiveAnalysisSupport {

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

    static final String SYSTEM_PROMPT = """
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

    private ObjectiveAnalysisSupport() {
    }

    /**
     * 모델 응답(JSON, 코드블록으로 감싸도 됨)을 해석한다. 태그는 알려진 코드의 1회 이상만 남긴다.
     * 객관화 문장은 사실 검증({@link ObjectiveFactGuard})을 통과한 경우에만 채우고, 아니면 null이다(원문으로 대신하지 않음).
     *
     * @throws JsonProcessingException 응답이 JSON이 아닐 때
     */
    static ObjectiveAnalysisResult parse(String raw, String originalEmotion, ObjectMapper objectMapper)
            throws JsonProcessingException {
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
                    // 모델이 만든 키는 임의의 글일 수 있어 로그에 남기지 않는다
                    log.warn("Objective analysis returned an unknown monster tag code");
                }
            });
        }
        String objectiveFact = payload.objectiveFact() == null ? null : payload.objectiveFact().strip();
        var violation = ObjectiveFactGuard.violation(originalEmotion, objectiveFact);
        if (violation.isPresent()) {
            log.warn("Objective analysis objective_fact rejected: reason={}", violation.get());
            objectiveFact = null;
        }
        return new ObjectiveAnalysisResult(objectiveFact, tagOccurrences);
    }

    private static String stripCodeFence(String value) {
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
