package com.example.metame_backend.domain.user.domain;

import java.util.Map;
import java.util.Set;

/**
 * 온보딩에서 정하는 상담 말투와 피드백 방식.
 * <p>
 * 값은 counseling 브랜치의 {@code ConversationStyle} enum 이름과 같아야 한다.
 * 밸런스 게임 경로는 4번(말투)과 5번(피드백 방식) 선택지를 그대로 매핑하고,
 * 한 문장 소개 경로는 AI가 추측한 값을 검증해서 쓴다. 값이 없거나 잘못되면 기본값을 쓴다.
 */
public record OnboardingStyle(String speechLevel, String feedbackStyle) {

    public static final String DEFAULT_SPEECH_LEVEL = "POLITE_CASUAL";
    public static final String DEFAULT_FEEDBACK_STYLE = "WARM_EMPATHY";

    private static final Set<String> SPEECH_LEVELS = Set.of("POLITE_FORMAL", "POLITE_CASUAL", "FRIENDLY_BANMAL", "PLAIN");
    private static final Set<String> FEEDBACK_STYLES = Set.of("WARM_EMPATHY", "FRANK", "EVIDENCE_BASED", "QUESTION");

    private static final Map<String, String> SPEECH_LEVEL_BY_ANSWER = Map.of(
            "정중한 존댓말", "POLITE_FORMAL",
            "편안한 존댓말", "POLITE_CASUAL",
            "친구 같은 반말", "FRIENDLY_BANMAL",
            "군더더기 없이 담백하게", "PLAIN");

    private static final Map<String, String> FEEDBACK_STYLE_BY_ANSWER = Map.of(
            "따뜻한 공감형", "WARM_EMPATHY",
            "솔직한 직언형", "FRANK",
            "근거 중심형", "EVIDENCE_BASED",
            "질문형", "QUESTION");

    public static OnboardingStyle defaults() {
        return new OnboardingStyle(DEFAULT_SPEECH_LEVEL, DEFAULT_FEEDBACK_STYLE);
    }

    /**
     * 밸런스 게임 답변(4번 말투, 5번 피드백 방식)에서 말투를 만든다. 선택지가 아니면 기본값.
     */
    public static OnboardingStyle fromBalanceAnswers(Map<String, Object> answers) {
        String speech = SPEECH_LEVEL_BY_ANSWER.getOrDefault(String.valueOf(answers.get("4")), DEFAULT_SPEECH_LEVEL);
        String feedback = FEEDBACK_STYLE_BY_ANSWER.getOrDefault(String.valueOf(answers.get("5")), DEFAULT_FEEDBACK_STYLE);
        return new OnboardingStyle(speech, feedback);
    }

    /**
     * AI가 추측한 값을 검증한다. enum에 없는 값은 각각 기본값으로 바꾼다.
     */
    public static OnboardingStyle normalize(String speechLevel, String feedbackStyle) {
        String speech = speechLevel != null && SPEECH_LEVELS.contains(speechLevel) ? speechLevel : DEFAULT_SPEECH_LEVEL;
        String feedback = feedbackStyle != null && FEEDBACK_STYLES.contains(feedbackStyle) ? feedbackStyle : DEFAULT_FEEDBACK_STYLE;
        return new OnboardingStyle(speech, feedback);
    }
}
