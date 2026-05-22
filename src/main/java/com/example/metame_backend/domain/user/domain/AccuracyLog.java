package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 정확도 로그 도메인 모델.
 * <p>
 * 사용자의 메타인지 정확도 변화를 시계열로 추적한다.
 */
@Getter
@Builder
public class AccuracyLog {

    private final UUID logId;
    private final UUID userId;
    private final int accuracyPercent;   // 정확도 스냅샷 (0~100)
    private final double xpDelta;        // XP 증감량
    private final double maeDelta;       // MAE 편차 감소량
    private final ScoreBasis scoreBasis; // 점수 산출 근거
    private final LocalDateTime createdAt;

    /**
     * 정확도가 특정 임계값 이상인지 확인한다.
     */
    public boolean meetsThreshold(int threshold) {
        return accuracyPercent >= threshold;
    }

    /**
     * 별명 언락 조건(80%) 충족 여부를 확인한다.
     */
    public boolean canUnlockNickname() {
        return meetsThreshold(80);
    }

    /**
     * 양의 성장이 있었는지 확인한다.
     */
    public boolean hasPositiveGrowth() {
        return xpDelta > 0 || maeDelta > 0;
    }
}
