package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.application.port.out.BranchRelationJudgePort.Judgment;
import com.example.metame_backend.domain.counseling.domain.branch.BranchRelationType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class BedrockBranchRelationJudgeTest {

    @Test
    void validAnswerIsRead() {
        Judgment j = BedrockBranchRelationJudge.parse(
                "{\"relation\": \"AMBIVALENCE\", \"confidence\": 0.8, \"summary\": \"마음이 엇갈린다\"}");

        assertThat(j.type()).isEqualTo(BranchRelationType.AMBIVALENCE);
        assertThat(j.confidence()).isCloseTo(0.8, within(1e-9));
        assertThat(j.summary()).isEqualTo("마음이 엇갈린다");
    }

    @Test
    void unknownLabelOrBrokenAnswerIsNone() {
        assertThat(BedrockBranchRelationJudge.parse("{\"relation\": \"SOMETHING\"}").type()).isEqualTo(BranchRelationType.NONE);
        assertThat(BedrockBranchRelationJudge.parse("관계가 없어 보입니다").type()).isEqualTo(BranchRelationType.NONE);
        assertThat(BedrockBranchRelationJudge.parse(null)).isEqualTo(Judgment.NONE);
    }

    @Test
    void confidenceIsClampedToUnitRange() {
        assertThat(BedrockBranchRelationJudge.parse("{\"relation\": \"CHANGE\", \"confidence\": 7}").confidence())
                .isEqualTo(1.0);
    }
}
