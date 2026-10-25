package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.domain.ConversationStyle;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle.FeedbackStyle;
import com.example.metame_backend.domain.counseling.domain.ConversationStyle.SpeechLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class CounselingPromptTest {

    @Test
    void defaultStyleIsPoliteCasualWithWarmEmpathy() {
        assertThat(ConversationStyle.DEFAULT.speechLevel()).isEqualTo(SpeechLevel.POLITE_CASUAL);
        assertThat(ConversationStyle.DEFAULT.feedbackStyle()).isEqualTo(FeedbackStyle.WARM_EMPATHY);
    }

    @ParameterizedTest
    @EnumSource(SpeechLevel.class)
    void everySpeechLevelIsReflectedInTheSystemPrompt(SpeechLevel level) {
        String system = CounselingPrompt.system(new ConversationStyle(level, FeedbackStyle.WARM_EMPATHY));

        assertThat(system).contains(level.directive());
    }

    @ParameterizedTest
    @EnumSource(FeedbackStyle.class)
    void everyFeedbackStyleIsReflectedInTheSystemPrompt(FeedbackStyle feedback) {
        String system = CounselingPrompt.system(new ConversationStyle(SpeechLevel.POLITE_CASUAL, feedback));

        assertThat(system).contains(feedback.directive());
    }

    @Test
    void safetyRulesStayInEveryStyle() {
        for (SpeechLevel level : SpeechLevel.values()) {
            for (FeedbackStyle feedback : FeedbackStyle.values()) {
                String system = CounselingPrompt.system(new ConversationStyle(level, feedback));
                // 스타일과 무관하게 위기 안내와 진단 금지는 항상 남아야 한다
                assertThat(system).contains("109").contains("의학적 진단");
            }
        }
    }

    @Test
    void differentStylesProduceDifferentPrompts() {
        String casual = CounselingPrompt.system(ConversationStyle.DEFAULT);
        String banmal = CounselingPrompt.system(new ConversationStyle(SpeechLevel.FRIENDLY_BANMAL, FeedbackStyle.FRANK));

        assertThat(casual).isNotEqualTo(banmal);
    }

    @Test
    void everyDirectiveIsNonBlankAndUnique() {
        var directives = new java.util.HashSet<String>();
        for (SpeechLevel level : SpeechLevel.values()) {
            assertThat(level.directive()).isNotBlank();
            directives.add(level.directive());
        }
        for (FeedbackStyle feedback : FeedbackStyle.values()) {
            assertThat(feedback.directive()).isNotBlank();
            directives.add(feedback.directive());
        }
        assertThat(directives).hasSize(SpeechLevel.values().length + FeedbackStyle.values().length);
    }
}
