package com.example.metame_backend.domain.counseling.domain.analysis;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 인사이트의 근거 (명세 §27). Source는 USER 메시지 하나다 (§30: Assistant 메시지는 근거가 아니다).
 * independenceGroupId는 같은 사건(배치)을 묶는다 (§29).
 */
public record InsightEvidence(
        UUID evidenceId,
        UUID insightId,
        UUID messageId,
        UUID batchId,
        EvidencePolarity polarity,
        double sourceReliability,
        double explicitness,
        UUID independenceGroupId,
        double weight,
        LocalDateTime createdAt) {}
