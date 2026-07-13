package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class AccuracyLog {

    private final UUID logId;
    private final UUID userId;
    private final BigDecimal accuracyPercent;
    private final double xpDelta;
    private final double maeDelta;
    private final ScoreBasis scoreBasis;
    private final UUID recordId;
    private final UUID triggerId;
    private final LocalDateTime createdAt;

    public boolean meetsThreshold(int threshold) {
        return accuracyPercent != null && accuracyPercent.compareTo(BigDecimal.valueOf(threshold)) >= 0;
    }

    public boolean canUnlockNickname() {
        return meetsThreshold(80);
    }

    public boolean hasPositiveGrowth() {
        return xpDelta > 0 || maeDelta > 0;
    }
}
