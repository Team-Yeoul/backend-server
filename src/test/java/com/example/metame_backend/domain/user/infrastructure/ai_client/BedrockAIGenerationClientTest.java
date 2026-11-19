package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("BedrockAIGenerationClient 단위 테스트")
class BedrockAIGenerationClientTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Mock
    private BedrockClaudeClient bedrockClaudeClient;

    @Mock
    private BedrockFlowClient bedrockFlowClient;

    private BedrockAIGenerationClient client;

    @BeforeEach
    void setUp() {
        client = new BedrockAIGenerationClient(bedrockClaudeClient, bedrockFlowClient);
        ReflectionTestUtils.setField(client, "onboardingFlowId", "flow-id");
        ReflectionTestUtils.setField(client, "onboardingAliasId", "alias-id");
    }

    private static FirstSentenceInput sentencePath() {
        return new FirstSentenceInput("나는 성장하는 사람이다\n문제해결력\n침착하다\n코딩",
                "문제해결력", "침착하다", "코딩");
    }

    private static FirstSentenceInput balancePath() {
        return new FirstSentenceInput("질문 1\n답: 꽤 알아요", null, null, null);
    }

    private static JsonNode flowResult(String validation, String sentence, String status, double confidence)
            throws Exception {
        return OBJECT_MAPPER.readTree("""
                {"validation": "%s",
                 "final_output": {"first_sentence": "%s", "status": "%s", "confidence": %s, "evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}}}
                """.formatted(validation, sentence, status, confidence));
    }

    @Nested
    @DisplayName("프롬프트 경로")
    class PromptPath {

        @Test
        @DisplayName("Flow가 꺼져 있으면 답변 텍스트로 프롬프트를 쓴다")
        void flowDisabled_usesPrompt() {
            given(bedrockClaudeClient.invoke(anyString(), eq(1024)))
                    .willReturn("나는 문제를 해결하는 사람이다.");

            String sentence = client.generateFirstSentence(sentencePath());

            assertThat(sentence).isEqualTo("나는 문제를 해결하는 사람이다.");
            verifyNoInteractions(bedrockFlowClient);
        }

        @Test
        @DisplayName("밸런스 게임 경로는 Flow가 켜져 있어도 프롬프트를 쓴다")
        void balancePath_usesPromptEvenWhenFlowEnabled() {
            ReflectionTestUtils.setField(client, "onboardingFlowEnabled", true);
            given(bedrockClaudeClient.invoke(anyString(), eq(1024)))
                    .willReturn("나는 차분하게 배우는 사람이다.");

            String sentence = client.generateFirstSentence(balancePath());

            assertThat(sentence).isEqualTo("나는 차분하게 배우는 사람이다.");
            verify(bedrockClaudeClient).invoke(anyString(), eq(1024));
            verifyNoInteractions(bedrockFlowClient);
        }
    }

    @Nested
    @DisplayName("말투 추측 응답 해석")
    class StyleParsing {

        @Test
        @DisplayName("JSON 응답의 말투와 피드백 방식을 읽는다")
        void parsesValidJson() {
            var style = BedrockAIGenerationClient.parseStyle(
                    "{\"speech_level\": \"PLAIN\", \"feedback_style\": \"QUESTION\"}");

            assertThat(style).isEqualTo(new com.example.metame_backend.domain.user.domain.OnboardingStyle("PLAIN", "QUESTION"));
        }

        @Test
        @DisplayName("코드펜스로 감싸진 응답도 읽는다")
        void parsesCodeFence() {
            var style = BedrockAIGenerationClient.parseStyle(
                    "```json\n{\"speech_level\": \"FRIENDLY_BANMAL\", \"feedback_style\": \"FRANK\"}\n```");

            assertThat(style).isEqualTo(new com.example.metame_backend.domain.user.domain.OnboardingStyle("FRIENDLY_BANMAL", "FRANK"));
        }

        @Test
        @DisplayName("enum에 없는 값은 기본값으로 바꾼다")
        void invalidValueFallsBack() {
            var style = BedrockAIGenerationClient.parseStyle(
                    "{\"speech_level\": \"SLANG\", \"feedback_style\": \"ROAST\"}");

            assertThat(style).isEqualTo(com.example.metame_backend.domain.user.domain.OnboardingStyle.defaults());
        }

        @Test
        @DisplayName("JSON이 아니면 예외가 난다. 호출한 쪽이 기본값을 쓴다")
        void notJsonThrows() {
            assertThatThrownBy(() -> BedrockAIGenerationClient.parseStyle("POLITE_FORMAL 입니다"))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("Flow 경로")
    class FlowPath {

        @Test
        @DisplayName("한 문장 소개 경로이고 Flow가 켜져 있으면 Flow 결과를 반환한다")
        void sentencePath_usesFlow() throws Exception {
            ReflectionTestUtils.setField(client, "onboardingFlowEnabled", true);
            given(bedrockFlowClient.invoke(eq("flow-id"), eq("alias-id"), any()))
                    .willReturn(flowResult("PASS", "나는 차분하게 성장하는 사람이다.", "INITIAL_HYPOTHESIS", 0.3));

            String sentence = client.generateFirstSentence(sentencePath());

            assertThat(sentence).isEqualTo("나는 차분하게 성장하는 사람이다.");
            verify(bedrockFlowClient).invoke(eq("flow-id"), eq("alias-id"), any());
            verify(bedrockClaudeClient, never()).invoke(anyString(), eq(1024));
        }

        @Test
        @DisplayName("Flow 검증 결과가 PASS나 FAIL이 아니면 예외가 난다")
        void invalidValidation_throws() throws Exception {
            ReflectionTestUtils.setField(client, "onboardingFlowEnabled", true);
            given(bedrockFlowClient.invoke(eq("flow-id"), eq("alias-id"), any()))
                    .willReturn(flowResult("MAYBE", "나는 사람이다.", "INITIAL_HYPOTHESIS", 0.3));

            assertThatThrownBy(() -> client.generateFirstSentence(sentencePath()))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("Flow 신뢰도가 0.20~0.35 범위를 벗어나면 예외가 난다")
        void confidenceOutOfRange_throws() throws Exception {
            ReflectionTestUtils.setField(client, "onboardingFlowEnabled", true);
            given(bedrockFlowClient.invoke(eq("flow-id"), eq("alias-id"), any()))
                    .willReturn(flowResult("PASS", "나는 사람이다.", "INITIAL_HYPOTHESIS", 0.9));

            assertThatThrownBy(() -> client.generateFirstSentence(sentencePath()))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
