package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.global.ai.ModelCallListener.ModelCall;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(ModelRunRecorder.class)
class ModelRunRecorderTest {

    @Autowired ModelRunRecorder recorder;
    @Autowired AiModelRunJpa runs;

    @Test
    void successfulCallIsRecordedWithItsLatencyAndTokens() {
        recorder.onCall(new ModelCall("BedrockMemoryAnalyzer", "anthropic.claude-sonnet-5", 1234L, 500L, 80L, true));

        assertThat(runs.findAll()).singleElement().satisfies(run -> {
            assertThat(run.getPurpose()).isEqualTo("BedrockMemoryAnalyzer");
            assertThat(run.getLatencyMs()).isEqualTo(1234L);
            assertThat(run.getInputTokenCount()).isEqualTo(500L);
            assertThat(run.getStatus()).isEqualTo("SUCCEEDED");
            assertThat(run.getProvider()).isEqualTo("bedrock");
        });
    }

    @Test
    void failedCallKeepsItsLatencyWithoutTokens() {
        recorder.onCall(new ModelCall("BedrockTopicJudge", "m", 900L, null, null, false));

        assertThat(runs.findAll()).singleElement().satisfies(run -> {
            assertThat(run.getStatus()).isEqualTo("FAILED");
            assertThat(run.getLatencyMs()).isEqualTo(900L);
            assertThat(run.getOutputTokenCount()).isNull();
        });
    }
}
