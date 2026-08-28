package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 사용자 프로필 도메인 모델.
 * <p>
 * 온보딩 시 수집된 사용자의 자기 인식 정보를 담는다.
 */
@Getter
@Builder
public class UserProfile {

    private final UUID profileId;
    private final UUID userId;
    private final String userFirstSentence;  // 사용자가 직접 작성한 첫 문장
    private final String selfStrength;       // 내가 생각하는 내 장점
    private final String othersFeedback;     // 남한테 자주 듣는 말
    private final String favoriteThing;      // 내가 좋아한다고 생각하는 것
    @With
    private final String aiFirstSentence;    // AI가 생성한 첫 문장
    private final Map<String, Object> accumulatedInsight;
    private final LocalDateTime insightUpdatedAt;

    /**
     * 사용자 입력과 AI 분석 결과가 다른지 확인한다.
     * <p>
     * Day0 문장과 AI 분석 결과 비교에 사용.
     */
    public boolean hasDivergence() {
        if (userFirstSentence == null || aiFirstSentence == null) {
            return false;
        }
        return !userFirstSentence.equalsIgnoreCase(aiFirstSentence);
    }

    /**
     * 온보딩이 완료되었는지 확인한다.
     */
    public boolean isOnboardingComplete() {
        return selfStrength != null && othersFeedback != null && favoriteThing != null;
    }
}
