package com.example.metame_backend.domain.diary.presentation.dto.response;

import com.example.metame_backend.domain.diary.domain.MetacogDeviation;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogDeviationDto;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogTriggerDto;

/** 트리거 단건 편차 분석 리포트 응답 */
public record MetacogTriggerReportResponse(
        MetacogTriggerDto trigger,
        MetacogDeviationDto deviation,
        String insight,
        InsightSource insightSource
) {

    /** AI가 생성한 인사이트인지, AI 실패 시 결정적 대체 문구인지 구분한다. */
    public enum InsightSource {
        AI,
        FALLBACK
    }

    public static MetacogTriggerReportResponse of(MetacogTrigger trigger, String insight, InsightSource source) {
        MetacogDeviationDto deviation = trigger.hasActualResult()
                ? MetacogDeviationDto.from(MetacogDeviation.of(trigger))
                : null;
        return new MetacogTriggerReportResponse(MetacogTriggerDto.from(trigger), deviation, insight, source);
    }
}
