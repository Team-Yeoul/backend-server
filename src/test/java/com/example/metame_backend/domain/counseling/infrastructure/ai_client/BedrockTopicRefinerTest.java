package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.TopicRefinementPort.Decision;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BedrockTopicRefinerTest {

    @Test
    void noSplitAnswerKeepsTheTopicWhole() {
        assertThat(BedrockTopicRefiner.parse("{\"split\": false}", 3)).isEqualTo(Decision.NO_SPLIT);
    }

    @Test
    void distinctFlowsAreReadWithTheirOccurrences() {
        Decision d = BedrockTopicRefiner.parse(
                "{\"split\": true, \"subtopics\": [{\"title\": \"달리기\", \"summary\": \"아침\", \"occurrences\": [0]},"
                        + " {\"title\": \"웨이트\", \"summary\": \"헬스장\", \"occurrences\": [1, 2]}]}", 3);

        assertThat(d.split()).isTrue();
        assertThat(d.subtopics()).extracting(s -> s.title()).containsExactly("달리기", "웨이트");
        assertThat(d.subtopics().get(1).occurrenceIndexes()).containsExactly(1, 2);
    }

    @Test
    void outOfRangeIndexesAreDroppedAndSingleSubtopicMeansNoSplit() {
        Decision d = BedrockTopicRefiner.parse(
                "{\"split\": true, \"subtopics\": [{\"title\": \"a\", \"occurrences\": [0, 9]},"
                        + " {\"title\": \"b\", \"occurrences\": [7]}]}", 2);

        assertThat(d).isEqualTo(Decision.NO_SPLIT);
    }

    @Test
    void unparseableOrMarkdownWrappedAnswerIsHandled() {
        assertThat(BedrockTopicRefiner.parse("나눌 필요가 없어 보입니다", 3)).isEqualTo(Decision.NO_SPLIT);
        assertThat(BedrockTopicRefiner.parse(null, 3)).isEqualTo(Decision.NO_SPLIT);
        assertThat(BedrockTopicRefiner.parse("```json\n{\"split\": false}\n```", 3)).isEqualTo(Decision.NO_SPLIT);
    }
}
