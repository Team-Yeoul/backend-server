package com.example.metame_backend.domain.counseling.domain.analysis;

import java.util.List;

/**
 * 질문 유형을 규칙으로 나눈다 (명세 §43). 모델 호출 없이 단서 표현으로 판단한다.
 * 규칙은 순서대로 확인하고 처음 맞는 것을 쓴다. 맞는 규칙이 없으면 OPEN_CONVERSATION이다.
 */
public final class QueryClassifier {

    private QueryClassifier() {}

    private static final List<Rule> RULES = List.of(
            new Rule(QueryType.RELATION_REASONING, List.of("왜", "때문", "원인", "이유", "영향")),
            new Rule(QueryType.EXACT_RECALL, List.of("언제", "전에 뭐", "지난번", "예전에", "기억나")),
            new Rule(QueryType.CURRENT_STATE, List.of("요즘", "지금", "최근", "오늘")),
            new Rule(QueryType.SELF_UNDERSTANDING, List.of("나는", "내가", "나에 대해", "나의", "내 성격", "나 같은"))
    );

    public static QueryType classify(String query) {
        if (query == null || query.isBlank()) {
            return QueryType.OPEN_CONVERSATION;
        }
        for (Rule rule : RULES) {
            for (String cue : rule.cues()) {
                if (query.contains(cue)) {
                    return rule.type();
                }
            }
        }
        return QueryType.OPEN_CONVERSATION;
    }

    private record Rule(QueryType type, List<String> cues) {}
}
