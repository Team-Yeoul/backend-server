package com.example.metame_backend.domain.diary.presentation.dto.base;

import com.example.metame_backend.domain.diary.domain.MetacogDeviation;

/**
 * 부호 있는 편차. 실제 − 예측 기준이며, 양수는 과소 예측, 음수는 과대 예측.
 * score_pts/satisfaction_pts는 점 차이, time_pct는 예측 시간 대비 상대 오차(%)다.
 */
public record MetacogDeviationDto(
        double scorePts,
        double timePct,
        double satisfactionPts
) {
    public static MetacogDeviationDto from(MetacogDeviation deviation) {
        return new MetacogDeviationDto(deviation.scorePts(), deviation.timePct(), deviation.satisfactionPts());
    }
}
