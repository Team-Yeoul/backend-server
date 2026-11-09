package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.AiModelRunEntity;
import com.example.metame_backend.global.ai.ModelCallListener;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/** Bedrock 호출마다 ai_model_runs에 한 줄을 남긴다. 지연 측정의 기준 데이터다. */
@Component
@RequiredArgsConstructor
public class ModelRunRecorder implements ModelCallListener {

    static final String PROVIDER = "bedrock";

    private final AiModelRunJpa runs;

    @Override
    public void onCall(ModelCall call) {
        runs.save(AiModelRunEntity.builder()
                .runId(UUID.randomUUID())
                .purpose(call.purpose())
                .provider(PROVIDER)
                .modelId(call.modelId())
                .inputTokenCount(call.inputTokens())
                .outputTokenCount(call.outputTokens())
                .latencyMs(call.latencyMs())
                .status(call.succeeded() ? "SUCCEEDED" : "FAILED")
                .createdAt(LocalDateTime.now())
                .build());
    }
}
