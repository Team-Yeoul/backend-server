package com.example.metame_backend.domain.user.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OnboardingStyle 단위 테스트")
class OnboardingStyleTest {

    @Nested
    @DisplayName("밸런스 게임 답변 매핑")
    class FromBalanceAnswers {

        @ParameterizedTest(name = "말투 \"{0}\" -> {1}")
        @CsvSource({
                "정중한 존댓말, POLITE_FORMAL",
                "편안한 존댓말, POLITE_CASUAL",
                "친구 같은 반말, FRIENDLY_BANMAL",
                "군더더기 없이 담백하게, PLAIN"
        })
        @DisplayName("4번 말투 선택지가 각 enum 값으로 매핑된다")
        void speechLevelMapping(String answer, String expected) {
            Map<String, Object> answers = new HashMap<>();
            answers.put("4", answer);
            answers.put("5", "따뜻한 공감형");

            assertThat(OnboardingStyle.fromBalanceAnswers(answers).speechLevel()).isEqualTo(expected);
        }

        @ParameterizedTest(name = "피드백 \"{0}\" -> {1}")
        @CsvSource({
                "따뜻한 공감형, WARM_EMPATHY",
                "솔직한 직언형, FRANK",
                "근거 중심형, EVIDENCE_BASED",
                "질문형, QUESTION"
        })
        @DisplayName("5번 피드백 방식 선택지가 각 enum 값으로 매핑된다")
        void feedbackStyleMapping(String answer, String expected) {
            Map<String, Object> answers = new HashMap<>();
            answers.put("4", "정중한 존댓말");
            answers.put("5", answer);

            assertThat(OnboardingStyle.fromBalanceAnswers(answers).feedbackStyle()).isEqualTo(expected);
        }

        @Test
        @DisplayName("선택지가 아닌 값이면 해당 항목만 기본값을 쓴다")
        void unknownChoice_usesDefaultForThatField() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("4", "모르겠어요");
            answers.put("5", "질문형");

            OnboardingStyle style = OnboardingStyle.fromBalanceAnswers(answers);

            assertThat(style.speechLevel()).isEqualTo("POLITE_CASUAL");
            assertThat(style.feedbackStyle()).isEqualTo("QUESTION");
        }
    }

    @Nested
    @DisplayName("AI 추측값 검증")
    class Normalize {

        @Test
        @DisplayName("enum에 있는 값은 그대로 쓴다")
        void validValues_kept() {
            OnboardingStyle style = OnboardingStyle.normalize("PLAIN", "FRANK");

            assertThat(style).isEqualTo(new OnboardingStyle("PLAIN", "FRANK"));
        }

        @Test
        @DisplayName("enum에 없는 값은 각각 기본값으로 바꾼다")
        void invalidValues_fallBackToDefaults() {
            OnboardingStyle style = OnboardingStyle.normalize("SLANG", "ROAST");

            assertThat(style).isEqualTo(OnboardingStyle.defaults());
        }

        @Test
        @DisplayName("null은 기본값으로 바꾼다")
        void nullValues_fallBackToDefaults() {
            assertThat(OnboardingStyle.normalize(null, null)).isEqualTo(OnboardingStyle.defaults());
        }
    }

    @Test
    @DisplayName("기본값은 POLITE_CASUAL과 WARM_EMPATHY다")
    void defaults() {
        assertThat(OnboardingStyle.defaults())
                .isEqualTo(new OnboardingStyle("POLITE_CASUAL", "WARM_EMPATHY"));
    }
}
