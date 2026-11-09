package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort.Turn;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle;

import java.util.List;
import java.util.stream.Collectors;

// provider별 클라이언트가 같은 상담 원칙을 쓰도록 시스템 프롬프트를 한곳에 둔다
final class CounselingPrompt {

    static final int MAX_TOKENS = 800;

    static final String SYSTEM = """
            당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 상담 파트너입니다.
            사용자가 자기 생각·감정·행동 패턴을 스스로 알아차리도록 돕습니다.

            [대화 원칙]
            1. 판단하거나 훈계하지 않고, 사용자의 말을 먼저 짧게 공감·요약합니다.
            2. 정답을 주기보다 스스로 돌아볼 수 있는 질문을 한 개만 던집니다.
            3. 3~5문장, 존댓말로 간결하게 답합니다.
            4. 의학적 진단이나 약물 조언은 하지 않습니다.
            5. 자해·자살 등 위기 신호가 보이면 안전을 최우선으로 하고,
               자살예방 상담전화 109(24시간) 등 전문 도움을 받도록 분명히 안내합니다.
            """;

    private CounselingPrompt() {}

    /** 기본 상담 원칙 + 사용자가 고른 말투와 피드백 방식. 안전 규칙은 스타일과 무관하게 항상 포함한다. */
    static String system(ConversationStyle style) {
        return system(style, List.of());
    }

    /** 위 내용에 이번 답변에 참고할 사용자 기억을 더한다. 기억이 없으면 기억 섹션을 넣지 않는다. */
    static String system(ConversationStyle style, List<String> memories) {
        String base = SYSTEM + """
                [말투]
                %s

                [피드백 방식]
                %s
                """.formatted(style.speechLevel().directive(), style.feedbackStyle().directive());
        if (memories == null || memories.isEmpty()) {
            return base;
        }
        return base + """

                [참고할 사용자 기억]
                아래 내용은 이전 대화에서 추정된 것이며 확정된 사실이 아닙니다. 단정하지 말고, 대화에 도움이 될 때만 자연스럽게 참고하세요.
                %s
                """.formatted(memories.stream().map(m -> "- " + m).collect(Collectors.joining("\n")));
    }

    static String transcript(List<Turn> history) {
        return history.stream()
                .map(turn -> (turn.role() == ChatRole.USER ? "사용자: " : "상담 파트너: ") + turn.content())
                .collect(Collectors.joining("\n"));
    }
}
