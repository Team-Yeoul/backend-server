package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class AccuracyLog {

    private final UUID logId;
    private final UUID userId;
    private final int accuracyPercent;
    private final double xpDelta;
    private final double maeDelta;
    private final ScoreBasis scoreBasis;
    private final UUID recordId;
    private final UUID triggerId;
    private final LocalDateTime createdAt;

    public boolean meetsThreshold(int threshold) {
        return accuracyPercent >= threshold;
    }

    public boolean canUnlockNickname() {
        return meetsThreshold(80);
    }

    public boolean hasPositiveGrowth() {
        return xpDelta > 0 || maeDelta > 0;
    }
}
