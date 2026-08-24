package com.example.metame_backend.domain.diary.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Builder
public class MetacogBetting {

    private final UUID bettingId;
    private final UUID triggerId;
    private final UUID userId;
    private final int bettingCoin;
    @With private final Double errorMargin;
    @With private final Boolean isBankrupt;
    @With private final Integer rewardCoin;
    private final LocalDateTime createdAt;

    /** 오차율이 10% 이하일 때 성공으로 판정한다. */
    public static boolean isSuccess(double errorMargin) {
        return errorMargin <= 10.0;
    }

    public static int calculateRewardCoin(int bettingCoin, double errorMargin) {
        if (isSuccess(errorMargin)) {
            double multiplier = 1.0 + Math.max(0.0, (10.0 - errorMargin) / 10.0);
            return (int) Math.round(bettingCoin * multiplier);
        }
        return 0;
    }

    public MetacogBetting submitResult(double errorMargin, boolean isBankrupt, int rewardCoin) {
        return this.withErrorMargin(errorMargin)
                .withIsBankrupt(isBankrupt)
                .withRewardCoin(rewardCoin);
    }
}
