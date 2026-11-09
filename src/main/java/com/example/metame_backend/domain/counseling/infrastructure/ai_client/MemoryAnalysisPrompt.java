package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.MemoryAnalyzerPort.AnalyzedMessage;
import com.example.metame_backend.domain.counseling.domain.analysis.InsightType;
import com.example.metame_backend.domain.counseling.domain.analysis.RelationType;

import java.util.List;
import java.util.stream.Collectors;

/** 기억 분석 프롬프트. 출력은 JSON 하나만 허용하고, 인사이트 근거는 사용자 발화로 제한한다 (명세 §30). */
final class MemoryAnalysisPrompt {

    private MemoryAnalysisPrompt() {}

    static String build(List<AnalyzedMessage> messages) {
        String transcript = messages.stream()
                .map(m -> "[" + m.index() + "] " + (m.fromUser() ? "사용자" : "상담 파트너") + ": " + m.content())
                .collect(Collectors.joining("\n"));
        return """
                당신은 대화에서 사용자에 대한 이해를 정리하는 신중한 분석기입니다.
                아래 대화를 읽고 JSON 객체 하나만 출력하세요. 설명 문장과 코드 블록은 쓰지 마세요. 줄바꿈과 들여쓰기 없이 한 줄로 출력하세요.

                출력 형식:
                {
                  "topics": [{"title": "짧은 주제명", "summary": "한 문장 요약", "messageIndexes": [0, 2]}],
                  "insights": [{"type": "종류", "content": "사용자에 대한 한 문장 이해", "quote": "근거가 된 사용자 발화의 원문 구절", "polarity": "SUPPORT 또는 OPPOSE", "explicitness": 0.0~1.0, "messageIndex": 0}],
                  "relations": [{"fromTitle": "주제명", "toTitle": "주제명", "type": "관계 종류", "confidence": 0.0~1.0, "summary": "관계 설명"}],
                  "summary": "이 대화의 두세 문장 요약"
                }

                [인사이트 원칙]
                1. 인사이트는 1~3개입니다. 사용자 발화에 직접 근거가 있는 것만 고르세요. 인사말, 날씨, 맞장구("네", "그렇군요")는 인사이트가 아닙니다.
                1-1. quote는 해당 사용자 발화에서 글자 그대로 옮긴 구절이어야 합니다. 발화에 없는 표현을 만들지 마세요. quote를 댈 수 없으면 그 인사이트는 쓰지 마세요.
                2. messageIndex는 반드시 "사용자" 발화의 인덱스입니다. 상담 파트너 발화에서는 인사이트를 만들지 마세요.
                3. 한 발화에서는 인사이트를 최대 1개만 만드세요. 같은 내용을 여러 종류로 쪼개지 마세요.
                3-1. 사용자가 말하지 않은 것을 추측해서 더하지 마세요. 말한 내용의 수준을 넘는 해석은 금지입니다.
                4. 종류 정의:
                   FACT: 사용자가 밝힌 객관적 사실(경력, 장소, 나이 등). 감정, 바람, 선호는 FACT가 아닙니다
                   PREFERENCE: 무엇을 좋아하거나 싫어한다는 선호
                   VALUE: 무엇을 중요하게 여긴다는 가치관. "중요하다", "제일", "항상" 같이 사용자가 가치를 명시할 때만 쓰세요
                   PATTERN: 반복되는 행동 습관. "항상", "늘", "매번", "또"처럼 반복이 말에 드러날 때만 쓰세요. 한 번의 상황 서술은 PATTERN이 아닙니다
                   AMBIVALENCE: 두 감정이나 생각이 동시에 있어 갈등하는 상태
                   UNCERTAINTY: 사용자가 스스로 모르거나 확신이 없다고 말한 상태. "모르겠어요", "헷갈려요", "확신이 없어요"처럼 본인이 그렇게 말할 때만 씁니다. 감정이 세다는 것만으로는 UNCERTAINTY가 아닙니다
                   CHANGE: 이전과 달라졌다고 스스로 말한 변화
                   INTERACTION_STYLE: 상담 파트너에게 원하는 대화 방식
                5. polarity: 사용자 말이 기존 이해를 지지하면 SUPPORT, 번복하거나 반박하면 OPPOSE입니다. 기본은 SUPPORT입니다.
                5-1. PREFERENCE는 "좋아해요", "싫어요", "편해요"처럼 호오나 편함이 드러날 때만 쓰세요. "힘들어요", "무서워요" 같은 감정 표현은 PREFERENCE가 아닙니다. 감정은 AMBIVALENCE 또는 UNCERTAINTY 중에서 고르세요.
                6. explicitness는 근거의 명시성입니다. 사용자가 그대로 말했으면 0.9~1.0, 말에서 간접적으로 읽히면 0.4~0.6, 약하게 암시되면 0.2~0.3입니다. 추측으로 1.0을 주지 마세요.

                [관계 원칙]
                7. 관계는 두 주제가 명확히 연결될 때만 만드세요. 사용자가 "~해서", "~때문에", "~뒤로", "~니까"처럼 원인을 말했다면 그 원인과 결과를 관계로 반드시 하나 이상 만드세요.
                8. 관계 종류 정의:
                   SUBTOPIC: A가 B의 한 종류이거나 B를 포함하는 상위-하위 관계 (예: 운동은 건강관리의 하위 주제)
                   PERCEIVED_CAUSE: 사용자가 A를 B의 원인이라고 말한 경우 (A가 B를 일으킨다고 본다)
                   INFLUENCES: A가 B에 영향을 준다고 사용자가 말했지만, 원인이라고 단정하지는 않은 경우
                   TENSION_WITH: A와 B가 서로 부딪치는 관계
                   RELATED: 연관은 있지만 방향이나 포함 관계가 분명하지 않은 경우
                9. 원인과 결과를 SUBTOPIC으로 쓰지 마세요. 원인과 결과는 PERCEIVED_CAUSE 또는 INFLUENCES입니다.

                [대화]
                %s
                """.formatted(transcript);
    }

    private static <E extends Enum<E>> String enumNames(Class<E> type) {
        return java.util.Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));
    }
}
