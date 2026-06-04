package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogTriggerDto;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;

public record MetacogTriggerDetailResponse(
        MetacogTriggerDto trigger,
        String insight
) {
    public static MetacogTriggerDetailResponse of(MetacogTriggerEntity entity, String insight) {
        return new MetacogTriggerDetailResponse(MetacogTriggerDto.from(entity), insight);
    }
}
