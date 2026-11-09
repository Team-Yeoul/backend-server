package com.example.metame_backend.domain.counseling.domain.analysis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import static org.assertj.core.api.Assertions.assertThat;

class QueryClassifierTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "왜 나는 자꾸 미루게 될까|RELATION_REASONING",
            "지난번에 말했던 일 기억나?|EXACT_RECALL",
            "요즘 내 상태가 어때 보여|CURRENT_STATE",
            "나는 어떤 사람인 것 같아|SELF_UNDERSTANDING",
            "오늘 날씨 좋다|CURRENT_STATE",
            "그냥 얘기하고 싶어|OPEN_CONVERSATION"
    })
    void classifiesByCueWords(String query, QueryType expected) {
        assertThat(QueryClassifier.classify(query)).isEqualTo(expected);
    }

    @Test
    void relationCueWinsOverOtherCues() {
        // "왜"(관계)와 "요즘"(현재) 단서가 함께 있으면 관계 규칙이 먼저 적용된다
        assertThat(QueryClassifier.classify("요즘 왜 이렇게 힘들까")).isEqualTo(QueryType.RELATION_REASONING);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void blankQueryIsOpenConversation(String query) {
        assertThat(QueryClassifier.classify(query)).isEqualTo(QueryType.OPEN_CONVERSATION);
    }
}
