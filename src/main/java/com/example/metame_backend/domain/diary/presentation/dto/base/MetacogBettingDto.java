package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogBettingEntity;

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
    public static MetacogBettingDto from(MetacogBettingEntity entity) {
        return new MetacogBettingDto(
                entity.getBettingId(),
                entity.getTriggerId(),
                entity.getBettingCoin(),
                entity.getErrorMargin(),
                entity.getIsBankrupt(),
                entity.getRewardCoin(),
                entity.getCreatedAt()
        );
    }
}
