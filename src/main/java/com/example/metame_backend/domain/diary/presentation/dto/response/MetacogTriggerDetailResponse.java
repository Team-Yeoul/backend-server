package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogTriggerDto;

public record MetacogTriggerDetailResponse(
        MetacogTriggerDto trigger,
        String insight
) {
    public static MetacogTriggerDetailResponse of(MetacogTrigger trigger, String insight) {
        return new MetacogTriggerDetailResponse(MetacogTriggerDto.from(trigger), insight);
    }
}
