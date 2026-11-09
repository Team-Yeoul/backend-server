package com.example.metame_backend.domain.counseling.infrastructure.ai_client;

import com.example.metame_backend.global.ai.BedrockClaudeClient;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ModelCallPurposeTest {

    @Test
    void purposeIsTheDomainClassThatMadeTheCall() {
        // 이 테스트 클래스는 domain 패키지 안에 있으므로 목적은 이 클래스 이름이다
        assertThat(BedrockClaudeClient.callerPurpose()).isEqualTo("ModelCallPurposeTest");
    }
}
