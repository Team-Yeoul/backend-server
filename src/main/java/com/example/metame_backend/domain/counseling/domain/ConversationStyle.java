package com.example.metame_backend.domain.counseling.domain;

/**
 * 온보딩에서 정한 상담 말투와 피드백 방식 (5/8·4/8 질문의 선택지).
 * 사용자 값이 없을 때는 DEFAULT를 쓴다 (한 문장 소개 경로의 사용자).
 */
public record ConversationStyle(SpeechLevel speechLevel, FeedbackStyle feedbackStyle) {

    public static final ConversationStyle DEFAULT = new ConversationStyle(SpeechLevel.POLITE_CASUAL, FeedbackStyle.WARM_EMPATHY);

    public enum SpeechLevel {
        POLITE_FORMAL("정중한 존댓말로 답하세요. 격식 있는 어미(-습니다, -습니까)를 쓰세요."),
        POLITE_CASUAL("편안한 존댓말로 답하세요. 부드러운 -요 체를 쓰세요."),
        FRIENDLY_BANMAL("친구처럼 편한 반말로 답하세요. 예의는 지키되 말끝은 반말로 쓰세요."),
        PLAIN("군더더기 없이 담백하게 답하세요. 꾸밈말과 감탄사를 빼고 짧은 문장으로 쓰세요.");

        private final String directive;

        SpeechLevel(String directive) {
            this.directive = directive;
        }

        public String directive() {
            return directive;
        }
    }

    public enum FeedbackStyle {
        WARM_EMPATHY("먼저 사용자의 감정을 공감하고, 잘한 점이 보이면 짚어 주세요."),
        FRANK("돌려 말하지 말고 보이는 패턴을 솔직하게 짚어 주세요. 단, 비난하지 마세요."),
        EVIDENCE_BASED("사용자의 말에서 근거가 되는 구체적인 표현을 인용해서 설명하세요."),
        QUESTION("답을 주기보다 스스로 돌아볼 질문을 중심으로 이끌어 주세요.");

        private final String directive;

        FeedbackStyle(String directive) {
            this.directive = directive;
        }

        public String directive() {
            return directive;
        }
    }
}
