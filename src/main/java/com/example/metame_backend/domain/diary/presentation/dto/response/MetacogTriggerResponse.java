package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogTriggerDto;

/** 트리거 생성·실제 결과 입력 응답 */
public record MetacogTriggerResponse(
        MetacogTriggerDto trigger
) {
    public static MetacogTriggerResponse of(MetacogTrigger trigger) {
        return new MetacogTriggerResponse(MetacogTriggerDto.from(trigger));
    }
}
