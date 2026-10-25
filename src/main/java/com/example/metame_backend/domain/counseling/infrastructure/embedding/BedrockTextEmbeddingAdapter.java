package com.example.metame_backend.domain.counseling.infrastructure.embedding;

import com.example.metame_backend.domain.counseling.application.port.out.TextEmbeddingPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bedrock 임베딩 호출 (Titan Text Embeddings V2). 같은 리전(ai.bedrock.region)의 모델만 사용한다.
 * 출력 차원은 요청에서 지정하고, 응답 차원이 다르면 저장하지 않도록 예외를 던진다.
 */
@Component
public class BedrockTextEmbeddingAdapter implements TextEmbeddingPort {

    private final BedrockRuntimeClient client;
    private final ObjectMapper objectMapper;
    private final String modelId;
    private final int dimension;

    public BedrockTextEmbeddingAdapter(
            BedrockRuntimeClient client,
            ObjectMapper objectMapper,
            @Value("${ai.embedding.model-id:amazon.titan-embed-text-v2:0}") String modelId,
            @Value("${ai.embedding.dimension:1024}") int dimension) {
        this.client = client;
        this.objectMapper = objectMapper;
        this.modelId = modelId;
        this.dimension = dimension;
    }

    @Override
    public float[] embed(String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("inputText", text);
        body.put("dimensions", dimension);
        body.put("normalize", true);

        InvokeModelResponse response = client.invokeModel(InvokeModelRequest.builder()
                .modelId(modelId)
                .contentType("application/json")
                .accept("application/json")
                .body(SdkBytes.fromUtf8String(toJson(body)))
                .build());

        JsonNode embedding = parse(response.body().asUtf8String()).get("embedding");
        if (embedding == null || !embedding.isArray() || embedding.isEmpty()) {
            throw new IllegalStateException("Bedrock 임베딩 응답에 embedding이 없습니다.");
        }
        if (embedding.size() != dimension) {
            throw new IllegalStateException("Bedrock 임베딩 차원 불일치: expected=" + dimension + ", actual=" + embedding.size());
        }
        float[] vector = new float[dimension];
        for (int i = 0; i < dimension; i++) {
            vector[i] = (float) embedding.get(i).asDouble();
        }
        return vector;
    }

    @Override
    public int dimension() {
        return dimension;
    }

    private String toJson(Map<String, Object> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new IllegalStateException("Bedrock 요청 직렬화 실패", e);
        }
    }

    private JsonNode parse(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new IllegalStateException("Bedrock 임베딩 응답 파싱 실패", e);
        }
    }
}
