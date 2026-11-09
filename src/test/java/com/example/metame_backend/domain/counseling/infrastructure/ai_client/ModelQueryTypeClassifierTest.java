package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ModelQueryTypeClassifierTest {

    static final String MODEL = "anthropic.claude-3-haiku-20240307-v1:0";

    @Mock BedrockClaudeClient bedrock;

    ModelQueryTypeClassifier classifier() {
        return new ModelQueryTypeClassifier(bedrock, new RuleQueryTypeClassifier(), MODEL);
    }

    @Test
    void modelAnswerIsUsedAndTheCheapEncoderModelIsCalled() {
        given(bedrock.invoke(anyString(), eq(ModelQueryTypeClassifier.MAX_TOKENS), eq(MODEL)))
                .willReturn("{\"query_type\":\"CURRENT_STATE\"}");

        assertThat(classifier().classify("요즘 자꾸 잠이 안 와요")).isEqualTo(QueryType.CURRENT_STATE);
        verify(bedrock).invoke(anyString(), anyInt(), eq(MODEL));
    }

    @Test
    void unparseableAnswerFallsBackToRules() {
        given(bedrock.invoke(anyString(), anyInt(), anyString())).willReturn("잘 모르겠어요");

        // 규칙은 "왜"를 관계 추론으로 본다
        assertThat(classifier().classify("왜 자꾸 미루게 될까")).isEqualTo(QueryType.RELATION_REASONING);
    }

    @Test
    void failedCallFallsBackToRules() {
        given(bedrock.invoke(anyString(), anyInt(), anyString()))
                .willThrow(new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED));

        assertThat(classifier().classify("지난번에 말했던 여행 기억나?")).isEqualTo(QueryType.EXACT_RECALL);
    }

    @Test
    void blankQueryNeverCallsTheModel() {
        assertThat(classifier().classify("  ")).isEqualTo(QueryType.OPEN_CONVERSATION);
        verify(bedrock, org.mockito.Mockito.never()).invoke(anyString(), anyInt(), anyString());
    }

    @Test
    void parseReadsTheTypeNameAnywhereInTheAnswer() {
        assertThat(ModelQueryTypeClassifier.parse("**SELF_UNDERSTANDING**")).isEqualTo(QueryType.SELF_UNDERSTANDING);
        assertThat(ModelQueryTypeClassifier.parse("nothing here")).isNull();
    }
}
