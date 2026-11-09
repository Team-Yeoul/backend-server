package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.BatchEmbeddingState;
import com.example.metame_backend.domain.counseling.domain.ChatBatch;
import com.example.metame_backend.domain.counseling.domain.ChatBatchStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

// embedding(vector) 컬럼은 매핑하지 않는다. 쓰기는 BatchEmbeddingJdbcAdapter가 한다.
@Entity
@Table(name = "ai_chat_batches")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatBatchEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID batchId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID sessionId;

    @Column(nullable = false, columnDefinition = "uuid")
    private UUID branchId;

    @Column(columnDefinition = "uuid")
    private UUID sideThreadId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatBatchStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BatchEmbeddingState embeddingState;

    @Column(name = "analysis_version", length = 50)
    private String analysisVersion;

    // 배치 종료 뒤 분석 호출이 채운다 (§84). 도메인 객체에는 싣지 않고 전용 갱신으로만 쓴다.
    @Column(columnDefinition = "text")
    private String summary;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public ChatBatchEntity withAnalysisVersion(String version) {
        this.analysisVersion = version;
        return this;
    }

    public ChatBatchEntity withSummary(String text) {
        this.summary = text;
        return this;
    }

    public static ChatBatchEntity fromDomain(ChatBatch domain) {
        return ChatBatchEntity.builder()
                .batchId(domain.getBatchId())
                .sessionId(domain.getSessionId())
                .branchId(domain.getBranchId())
                .sideThreadId(domain.getSideThreadId())
                .status(domain.getStatus())
                .embeddingState(domain.getEmbeddingState())
                .analysisVersion(domain.getAnalysisVersion())
                .createdAt(domain.getCreatedAt())
                .updatedAt(domain.getUpdatedAt())
                .build();
    }

    public ChatBatch toDomain() {
        return ChatBatch.builder()
                .batchId(batchId)
                .sessionId(sessionId)
                .branchId(branchId)
                .sideThreadId(sideThreadId)
                .status(status)
                .embeddingState(embeddingState)
                .analysisVersion(analysisVersion)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
    }
}
