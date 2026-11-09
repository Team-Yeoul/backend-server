package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.ResponseTraceStorePort;
import com.example.metame_backend.domain.counseling.domain.trace.ResponseTrace;
import com.example.metame_backend.domain.counseling.infrastructure.entity.AiResponseTraceEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ResponseTraceRepositoryAdapter implements ResponseTraceStorePort {

    private final AiResponseTraceJpa traces;

    @Override
    public void save(ResponseTrace trace) {
        traces.save(AiResponseTraceEntity.builder()
                .traceId(UUID.randomUUID())
                .assistantMessageId(trace.assistantMessageId())
                .selectedIntent(trace.selectedIntent().name())
                .executionRoute(trace.executionRoute())
                .modelProvider(trace.modelProvider())
                .modelId(trace.modelId())
                .retrievalPolicyVersion(trace.retrievalPolicyVersion())
                .createdAt(LocalDateTime.now())
                .build());
    }
}
