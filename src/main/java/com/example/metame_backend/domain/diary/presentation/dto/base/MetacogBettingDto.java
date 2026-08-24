package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.domain.MetacogBetting;

import java.time.LocalDateTime;
import java.util.UUID;

public record MetacogBettingDto(
        UUID bettingId,
        UUID triggerId,
        int bettingCoin,
        Double errorMargin,
        Boolean isBankrupt,
        Integer rewardCoin,
        LocalDateTime createdAt
) {
    public static MetacogBettingDto from(MetacogBetting betting) {
        return new MetacogBettingDto(
                betting.getBettingId(),
                betting.getTriggerId(),
                betting.getBettingCoin(),
                betting.getErrorMargin(),
                betting.getIsBankrupt(),
                betting.getRewardCoin(),
                betting.getCreatedAt()
        );
    }
}
