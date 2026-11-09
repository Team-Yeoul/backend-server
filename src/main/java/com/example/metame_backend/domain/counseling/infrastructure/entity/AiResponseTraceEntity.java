package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** 응답 추적 (명세 §66). JSONB 열(의도 가설, 검색 문맥)은 아직 채우지 않아 매핑하지 않는다. */
@Entity
@Table(name = "ai_response_traces")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiResponseTraceEntity {

    @Id
    @Column(name = "trace_id", columnDefinition = "uuid")
    private UUID traceId;

    @Column(name = "assistant_message_id", nullable = false, unique = true, columnDefinition = "uuid")
    private UUID assistantMessageId;

    @Column(name = "selected_intent", length = 255)
    private String selectedIntent;

    @Column(name = "execution_route", length = 255)
    private String executionRoute;

    @Column(name = "model_provider", length = 50)
    private String modelProvider;

    @Column(name = "model_id", length = 255)
    private String modelId;

    @Column(name = "retrieval_policy_version", length = 50)
    private String retrievalPolicyVersion;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
