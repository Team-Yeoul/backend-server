package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.domain.counseling.domain.trace.ResponseTrace;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(ResponseTraceRepositoryAdapter.class)
class ResponseTraceRepositoryAdapterTest {

    @Autowired ResponseTraceRepositoryAdapter traces;
    @Autowired AiResponseTraceJpa jpa;

    @Test
    void traceKeepsIntentRouteModelAndPolicy() {
        UUID message = UUID.randomUUID();
        traces.save(new ResponseTrace(message, QueryType.CURRENT_STATE, "memories:2", "bedrock",
                "anthropic.claude-sonnet-5", "retrieval-v1"));

        assertThat(jpa.findAll()).singleElement().satisfies(t -> {
            assertThat(t.getAssistantMessageId()).isEqualTo(message);
            assertThat(t.getSelectedIntent()).isEqualTo("CURRENT_STATE");
            assertThat(t.getExecutionRoute()).isEqualTo("memories:2");
            assertThat(t.getModelId()).isEqualTo("anthropic.claude-sonnet-5");
            assertThat(t.getRetrievalPolicyVersion()).isEqualTo("retrieval-v1");
        });
    }
}
