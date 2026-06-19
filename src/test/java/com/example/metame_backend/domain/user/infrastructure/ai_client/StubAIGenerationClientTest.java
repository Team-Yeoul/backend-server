package com.example.metame_backend.domain.user.infrastructure.ai_client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("StubAIGenerationClient 단위 테스트")
class StubAIGenerationClientTest {

    private final StubAIGenerationClient client = new StubAIGenerationClient();

    @Test
    @DisplayName("generateFirstSentence()는 non-null 문자열을 반환한다")
    void generateFirstSentence_returnsNonNull() {
        String result = client.generateFirstSentence("문제해결력", "침착하다", "코딩");
        assertThat(result).isNotNull().isNotBlank();
    }

    @Test
    @DisplayName("generateFirstSentence()는 입력값을 활용한 문자열을 반환한다")
    void generateFirstSentence_containsInput() {
        String selfStrength = "문제해결력";
        String result = client.generateFirstSentence(selfStrength, "침착하다", "코딩");
        assertThat(result).contains(selfStrength);
    }
}
