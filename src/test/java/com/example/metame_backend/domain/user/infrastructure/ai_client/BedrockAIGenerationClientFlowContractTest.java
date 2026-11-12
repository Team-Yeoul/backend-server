package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 온보딩 첫 문장 Flow의 입력 구성과 출력 검증 계약 테스트 (Flow 호출은 Mock).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BedrockAIGenerationClient 온보딩 Flow 계약 테스트")
class BedrockAIGenerationClientFlowContractTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock private BedrockClaudeClient bedrockClaudeClient;
    @Mock private BedrockFlowClient bedrockFlowClient;

    private BedrockAIGenerationClient client;

    @BeforeEach
    void setUp() {
        client = new BedrockAIGenerationClient(bedrockClaudeClient, bedrockFlowClient);
        ReflectionTestUtils.setField(client, "onboardingFlowId", "S8JF912AN0");
        ReflectionTestUtils.setField(client, "onboardingAliasId", "QFWY1QE7YP");
        ReflectionTestUtils.setField(client, "onboardingFlowEnabled", true);
    }

    private static FirstSentenceInput sentencePath() {
        return new FirstSentenceInput("나는 꾸준히 배우는 사람이다\n끈기\n차분하다\n그림", "끈기", "차분하다", "그림");
    }

    private void flowReturns(String json) throws Exception {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willReturn(MAPPER.readTree(json));
    }

    private static String response(String validation, String finalOutput) {
        return "{\"validation\":\"%s\",\"errors\":[],\"final_output\":%s,\"corrected_output\":null}"
                .formatted(validation, finalOutput);
    }

    private static String output(String sentence, String status, double confidence) {
        return "{\"first_sentence\":%s,\"status\":\"%s\",\"confidence\":%s,\"evidence\":{\"self_strength\":\"근거\",\"others_feedback\":\"근거\",\"self_interest\":\"근거\"}}"
                .formatted(sentence == null ? "null" : "\"" + sentence + "\"", status, confidence);
    }

    @Test
    @DisplayName("Flow 입력은 onboarding 아래 self_strength, others_feedback, self_interest(=좋아하는 것) 세 값만 담는다")
    @SuppressWarnings("unchecked")
    void flowInputStructure() throws Exception {
        flowReturns(response("PASS", output("나는 끈기 있게 배우는 사람이다.", "INITIAL_HYPOTHESIS", 0.3)));

        client.generateFirstSentence(sentencePath());

        ArgumentCaptor<Object> input = ArgumentCaptor.forClass(Object.class);
        verify(bedrockFlowClient).invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), input.capture());
        assertThat((Map<String, Object>) input.getValue()).isEqualTo(Map.of("onboarding", Map.of(
                "self_strength", "끈기",
                "others_feedback", "차분하다",
                "self_interest", "그림")));
        // 사용자가 쓴 한 문장(myOneSentence)은 Flow 입력에 포함되지 않는다
        assertThat(MAPPER.writeValueAsString(input.getValue())).doesNotContain("꾸준히 배우는");
        verify(bedrockClaudeClient, never()).invoke(anyString(), anyInt());
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.20, 0.35})
    @DisplayName("신뢰도 경계값 0.20과 0.35는 받아들이고 앞뒤 공백을 제거한다")
    void confidenceBoundariesAccepted(double confidence) throws Exception {
        flowReturns(response("PASS", output("  나는 끈기 있게 배우는 사람이다.  ", "INITIAL_HYPOTHESIS", confidence)));

        assertThat(client.generateFirstSentence(sentencePath())).isEqualTo("나는 끈기 있게 배우는 사람이다.");
    }

    @Test
    @DisplayName("first_sentence가 없으면 예외가 난다")
    void missingSentence_throws() throws Exception {
        flowReturns(response("PASS", output(null, "INITIAL_HYPOTHESIS", 0.3)));
        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("status가 INITIAL_HYPOTHESIS가 아니면 예외가 난다")
    void wrongStatus_throws() throws Exception {
        flowReturns(response("PASS", output("나는 사람이다.", "CONFIRMED", 0.3)));
        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("final_output이 없으면 예외가 난다")
    void missingFinalOutput_throws() throws Exception {
        flowReturns("{\"validation\":\"PASS\"}");
        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Flow 호출 예외(타임아웃 등)는 클라이언트에서 Claude 직접 호출로 넘어가지 않고 그대로 전파된다")
    void flowException_propagatesWithoutDirectClaude() {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any()))
                .willThrow(new IllegalStateException("Bedrock Flow invocation failed"));

        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath()))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bedrockClaudeClient);
    }

    @Test
    @DisplayName("Flow가 켜져 있어도 세 항목 중 하나가 비면 Flow 대신 기존 프롬프트를 쓴다")
    void blankField_usesPrompt() {
        given(bedrockClaudeClient.invoke(anyString(), eq(1024))).willReturn("나는 배우는 사람이다.");

        String sentence = client.generateFirstSentence(
                new FirstSentenceInput("나는 꾸준히 배우는 사람이다\n끈기\n \n그림", "끈기", " ", "그림"));

        assertThat(sentence).isEqualTo("나는 배우는 사람이다.");
        verifyNoInteractions(bedrockFlowClient);
    }

    // 수정 전에는 불일치를 거르지 않고 final_output을 썼다 (결함 재현 테스트였음)
    @Test
    @DisplayName("FAIL이고 final_output과 corrected_output이 다르면 검증 실패로 예외가 난다")
    void failWithMismatchedCorrection_throws() throws Exception {
        JsonNode response = MAPPER.readTree("""
                {"validation":"FAIL","errors":["x"],
                 "final_output":{"first_sentence":"나는 최종 문장인 사람이다.","status":"INITIAL_HYPOTHESIS","confidence":0.3,"evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}},
                 "corrected_output":{"first_sentence":"나는 다른 문장인 사람이다.","status":"INITIAL_HYPOTHESIS","confidence":0.3,"evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}}}
                """);
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willReturn(response);

        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("corrected_output");
    }

    @Test
    @DisplayName("FAIL이고 final_output이 corrected_output과 구조적으로 같으면(키 순서 무관) 수정된 문장을 쓴다")
    void failWithMatchingCorrection_usesSentence() throws Exception {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willReturn(MAPPER.readTree("""
                {"validation":"FAIL","errors":["confidence 범위 수정"],
                 "final_output":{"first_sentence":"나는 끈기 있게 배우는 사람이다.","status":"INITIAL_HYPOTHESIS","confidence":0.3,"evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}},
                 "corrected_output":{"confidence":0.3,"status":"INITIAL_HYPOTHESIS","first_sentence":"나는 끈기 있게 배우는 사람이다.","evidence":{"self_strength":"근거","others_feedback":"근거","self_interest":"근거"}}}
                """));

        assertThat(client.generateFirstSentence(sentencePath())).isEqualTo("나는 끈기 있게 배우는 사람이다.");
    }

    @Test
    @DisplayName("FAIL인데 corrected_output이 없으면 검증 실패로 예외가 난다")
    void failWithoutCorrection_throws() throws Exception {
        flowReturns(response("FAIL", output("나는 끈기 있게 배우는 사람이다.", "INITIAL_HYPOTHESIS", 0.3)));

        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Flow 응답이 JSON이 아니어서 BedrockFlowClient가 실패하면 예외가 전파되고 Claude는 호출하지 않는다")
    void invalidJsonFromFlow_propagates() {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willThrow(new IllegalStateException(
                "Bedrock Flow invocation failed",
                new com.fasterxml.jackson.core.JsonParseException(null, "Unrecognized token")));

        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath())).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bedrockClaudeClient);
    }

    @Test
    @DisplayName("Flow가 TimeoutException으로 끝나면 예외가 전파되고 Claude는 호출하지 않는다")
    void timeoutFromFlow_propagates() {
        given(bedrockFlowClient.invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any())).willThrow(new IllegalStateException(
                "Bedrock Flow invocation timed out after 90s", new java.util.concurrent.TimeoutException()));

        assertThatThrownBy(() -> client.generateFirstSentence(sentencePath()))
                .isInstanceOf(IllegalStateException.class)
                .hasRootCauseInstanceOf(java.util.concurrent.TimeoutException.class);
        verifyNoInteractions(bedrockClaudeClient);
    }
}
