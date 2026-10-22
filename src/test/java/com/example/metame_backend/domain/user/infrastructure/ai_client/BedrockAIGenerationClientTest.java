package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
@DisplayName("BedrockAIGenerationClient 단위 테스트")
class BedrockAIGenerationClientTest {

    @Mock
    private BedrockClaudeClient bedrockClaudeClient;

    @Mock
    private BedrockFlowClient bedrockFlowClient;

    private BedrockAIGenerationClient client;

    @BeforeEach
    void setUp() {
        client = new BedrockAIGenerationClient(bedrockClaudeClient, bedrockFlowClient);
    }

    @Test
    @DisplayName("Bedrock 응답을 그대로 첫 문장으로 반환한다")
    void generateFirstSentence_returnsBedrockResponse() {
        given(bedrockClaudeClient.invoke(any(), eq(1024)))
                .willReturn("나는 문제를 해결하는 사람이다.");

        String sentence = client.generateFirstSentence("문제해결력", "침착하다", "코딩");

        assertThat(sentence).isEqualTo("나는 문제를 해결하는 사람이다.");
    }
}
