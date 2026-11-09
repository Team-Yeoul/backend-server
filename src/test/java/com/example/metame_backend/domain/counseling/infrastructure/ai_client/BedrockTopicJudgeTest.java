package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.TopicJudgePort.TopicText;
import com.example.metame_backend.domain.counseling.domain.analysis.TopicJudgment;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class BedrockTopicJudgeTest {

    @Mock BedrockClaudeClient bedrock;

    @ParameterizedTest
    @CsvSource({
            "SAME, SAME",
            "PARENT_OF, PARENT_OF",
            "RELATED., RELATED",
            "DISTINCT, DISTINCT",
            "maybe the same, DISTINCT",
            "NOT SAME, DISTINCT"
    })
    void answerIsReadAsOneJudgmentWordOrDistinct(String raw, TopicJudgment expected) {
        assertThat(BedrockTopicJudge.parse(raw)).isEqualTo(expected);
    }

    @Test
    void markdownEmphasisBeforeTheWordIsIgnored() {
        assertThat(BedrockTopicJudge.parse("**CHILD_OF**\n\n근거: 요가는 운동의 한 종류다")).isEqualTo(TopicJudgment.CHILD_OF);
    }

    @Test
    void surroundingSpaceAndLowerCaseAreAccepted() {
        assertThat(BedrockTopicJudge.parse(" child_of\n")).isEqualTo(TopicJudgment.CHILD_OF);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void emptyAnswerIsDistinct(String raw) {
        assertThat(BedrockTopicJudge.parse(raw)).isEqualTo(TopicJudgment.DISTINCT);
    }

    @Test
    void judgeAsksTheModelWithTheBoundedTokenBudgetAndReadsTheAnswer() {
        given(bedrock.invoke(anyString(), anyInt())).willReturn("RELATED");

        var judgment = new BedrockTopicJudge(bedrock).judge(new TopicText("요가", "몸 풀기"),
                new TopicText("운동", null));

        assertThat(judgment).isEqualTo(TopicJudgment.RELATED);
        org.mockito.Mockito.verify(bedrock).invoke(anyString(), org.mockito.ArgumentMatchers.eq(BedrockTopicJudge.MAX_TOKENS));
    }
}
