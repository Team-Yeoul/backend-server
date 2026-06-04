package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogBettingDto;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogBettingEntity;

public record MetacogBettingResponse(MetacogBettingDto betting) {
    public static MetacogBettingResponse of(MetacogBettingEntity entity) {
        return new MetacogBettingResponse(MetacogBettingDto.from(entity));
    }
}
