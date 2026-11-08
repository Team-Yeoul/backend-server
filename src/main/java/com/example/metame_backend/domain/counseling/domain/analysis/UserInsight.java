package com.example.metame_backend.domain.counseling.domain.analysis;

import java.time.LocalDateTime;
import java.util.UUID;

/** 사용자에 대한 이해 (명세 §26). 근거(Evidence)로 신뢰도와 안정성을 계산한다. */
public record UserInsight(
        UUID insightId,
        UUID userId,
        InsightType insightType,
        String content,
        double confidence,
        double stability,
        InsightStatus status,
        String analysisVersion,
        LocalDateTime firstObservedAt,
        LocalDateTime lastReinforcedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
