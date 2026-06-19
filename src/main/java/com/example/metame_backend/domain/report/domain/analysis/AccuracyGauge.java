package com.example.metame_backend.domain.report.domain.analysis;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AccuracyGauge {

    private static final double NICKNAME_UNLOCK_THRESHOLD = 80.0;

    private final double accuracy;
    private final boolean nicknameUnlocked;

    public static AccuracyGauge of(double accuracy) {
        return AccuracyGauge.builder()
                .accuracy(accuracy)
                .nicknameUnlocked(accuracy >= NICKNAME_UNLOCK_THRESHOLD)
                .build();
    }

    public boolean isSufficientForNickname() {
        return nicknameUnlocked;
    }
}
