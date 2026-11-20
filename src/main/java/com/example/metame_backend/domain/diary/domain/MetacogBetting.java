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

    /** 정산(결과 입력)이 끝난 베팅인지 확인한다. 오차율이 기록되면 정산된 것이다. */
    public boolean isSettled() {
        return errorMargin != null;
    }

    public MetacogBetting submitResult(double errorMargin, boolean isBankrupt, int rewardCoin) {
        // 같은 베팅을 두 번 정산하면 보상이 중복 지급되므로 도메인에서도 막는다(서비스가 먼저 409로 거절한다)
        if (isSettled()) {
            throw new IllegalStateException("이미 정산된 메타인지 베팅입니다: bettingId=" + bettingId);
        }
        return this.withErrorMargin(errorMargin)
                .withIsBankrupt(isBankrupt)
                .withRewardCoin(rewardCoin);
    }
}
