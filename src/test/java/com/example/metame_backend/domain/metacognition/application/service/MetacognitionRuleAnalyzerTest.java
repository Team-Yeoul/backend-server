package com.example.metame_backend.domain.metacognition.application.service;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionLens;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MetacognitionRuleAnalyzerTest {

    private final MetacognitionRuleAnalyzer analyzer = new MetacognitionRuleAnalyzer();

    @Test
    void detectsDepthThreeWhenUserQuestionsOwnInterpretation() {
        var tags = analyzer.analyze("불안해서 어렵게 느낀 것 같다. 그런데 이 해석도 내가 책임을 피하려고 만든 핑계일 수 있어서 검증해봐야겠다.");

        assertThat(tags)
                .anySatisfy(tag -> {
                    assertThat(tag.getLens()).isEqualTo(MetacognitionLens.EMOTION);
                    assertThat(tag.getDepth()).isEqualTo(3);
                });
    }

    @Test
    void appliesValueOverMotivationTieBreak() {
        var tags = analyzer.analyze("인정을 받고 싶었지만, 정직이라는 가치를 중요하게 여긴다면서 방금 행동은 그 원칙과 맞지 않았다.");

        assertThat(tags).anyMatch(tag -> tag.getLens() == MetacognitionLens.VALUE_ALIGNMENT);
        assertThat(tags).noneMatch(tag -> tag.getLens() == MetacognitionLens.MOTIVATION);
    }
}
