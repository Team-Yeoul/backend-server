package com.example.metame_backend.domain.counseling.infrastructure.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** AI 모델 호출 기록 (명세 §73). 지연은 모델에 요청을 보낸 시점부터 응답까지다. */
@Entity
@Table(name = "ai_model_runs")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiModelRunEntity {

    @Id
    @Column(name = "run_id", columnDefinition = "uuid")
    private UUID runId;

    @Column(length = 255)
    private String purpose;

    @Column(length = 50)
    private String provider;

    @Column(name = "model_id", length = 255)
    private String modelId;

    @Column(name = "input_token_count")
    private Long inputTokenCount;

    @Column(name = "output_token_count")
    private Long outputTokenCount;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(length = 50)
    private String status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
