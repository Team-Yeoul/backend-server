package com.example.metame_backend.domain.counseling.infrastructure.embedding;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BedrockTextEmbeddingAdapterTest {

    @Mock BedrockRuntimeClient client;
    final ObjectMapper mapper = new ObjectMapper();
    BedrockTextEmbeddingAdapter adapter;

    @BeforeEach
    void setup() {
        adapter = new BedrockTextEmbeddingAdapter(client, mapper, "amazon.titan-embed-text-v2:0", 3);
    }

    private static InvokeModelResponse response(String json) {
        return InvokeModelResponse.builder().body(SdkBytes.fromUtf8String(json)).build();
    }

    @Test
    void requestCarriesModelInputDimensionAndNormalize() throws Exception {
        given(client.invokeModel(any(InvokeModelRequest.class)))
                .willReturn(response("{\"embedding\":[0.1,0.2,0.3],\"inputTextTokenCount\":4}"));

        adapter.embed("상담 원문");

        ArgumentCaptor<InvokeModelRequest> captor = ArgumentCaptor.forClass(InvokeModelRequest.class);
        verify(client).invokeModel(captor.capture());
        InvokeModelRequest sent = captor.getValue();
        assertThat(sent.modelId()).isEqualTo("amazon.titan-embed-text-v2:0");
        assertThat(sent.contentType()).isEqualTo("application/json");
        JsonNode body = mapper.readTree(sent.body().asUtf8String());
        assertThat(body.get("inputText").asText()).isEqualTo("상담 원문");
        assertThat(body.get("dimensions").asInt()).isEqualTo(3);
        assertThat(body.get("normalize").asBoolean()).isTrue();
    }

    @Test
    void parsesEmbeddingVector() {
        given(client.invokeModel(any(InvokeModelRequest.class)))
                .willReturn(response("{\"embedding\":[0.5,-0.25,1.0]}"));

        assertThat(adapter.embed("x")).containsExactly(0.5f, -0.25f, 1.0f);
    }

    @Test
    void missingEmbeddingFieldIsRejected() {
        given(client.invokeModel(any(InvokeModelRequest.class))).willReturn(response("{\"inputTextTokenCount\":4}"));

        assertThatThrownBy(() -> adapter.embed("x")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void wrongDimensionIsRejected() {
        given(client.invokeModel(any(InvokeModelRequest.class))).willReturn(response("{\"embedding\":[0.1,0.2]}"));

        assertThatThrownBy(() -> adapter.embed("x")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("차원 불일치");
    }

    @Test
    void malformedJsonIsRejected() {
        given(client.invokeModel(any(InvokeModelRequest.class))).willReturn(response("not json"));

        assertThatThrownBy(() -> adapter.embed("x")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void modelErrorPropagatesSoTheWorkerRetriesLater() {
        given(client.invokeModel(any(InvokeModelRequest.class))).willThrow(new RuntimeException("throttled"));

        assertThatThrownBy(() -> adapter.embed("x")).isInstanceOf(RuntimeException.class);
    }

    @Test
    void reportsConfiguredDimension() {
        assertThat(adapter.dimension()).isEqualTo(3);
    }
}
