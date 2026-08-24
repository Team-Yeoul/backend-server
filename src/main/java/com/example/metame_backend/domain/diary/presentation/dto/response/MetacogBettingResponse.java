package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.MetacogBetting;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogBettingDto;

public record MetacogBettingResponse(MetacogBettingDto betting) {
    public static MetacogBettingResponse of(MetacogBetting betting) {
        return new MetacogBettingResponse(MetacogBettingDto.from(betting));
    }
}
