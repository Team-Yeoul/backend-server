package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.UserProfile;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "user_profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserProfileEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "profile_id", updatable = false, nullable = false)
    private UUID profileId;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    /**
     * Day0 온보딩 — 사용자가 직접 작성한 '나의 첫 문장'.
     * 봉인 후 데이터가 충분히 쌓이면 AI 분석 결과(aiFirstSentence)와 나란히 비교된다.
     */
    @Column(name = "user_first_sentence", length = 500)
    private String userFirstSentence;

    @Column(name = "self_strength", length = 200)
    private String selfStrength;

    @Column(name = "others_feedback", length = 200)
    private String othersFeedback;

    @Column(name = "favorite_thing", length = 200)
    private String favoriteThing;

    @Column(name = "ai_first_sentence")
    private String aiFirstSentence;

    @Column(name = "first_monster_id")
    private UUID firstMonsterId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "first_cogni_features")
    private List<String> firstCogniFeatures;

    @Column(name = "speech_level", length = 20)
    private String speechLevel;

    @Column(name = "feedback_style", length = 20)
    private String feedbackStyle;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "accumulated_insight")
    private Map<String, Object> accumulatedInsight;

    @Column(name = "insight_updated_at")
    private LocalDateTime insightUpdatedAt;

    public void updateAiFirstSentence(String aiFirstSentence) {
        this.aiFirstSentence = aiFirstSentence;
    }

    public void updateAccumulatedInsight(Map<String, Object> accumulatedInsight, LocalDateTime insightUpdatedAt) {
        this.accumulatedInsight = accumulatedInsight;
        this.insightUpdatedAt = insightUpdatedAt;
    }

    /**
     * Entity를 도메인 모델로 변환한다.
     */
    public UserProfile toDomain() {
        return UserProfile.builder()
                .profileId(profileId)
                .userId(userId)
                .userFirstSentence(userFirstSentence)
                .selfStrength(selfStrength)
                .othersFeedback(othersFeedback)
                .favoriteThing(favoriteThing)
                .aiFirstSentence(aiFirstSentence)
                .firstMonsterId(firstMonsterId)
                .firstCogniFeatures(firstCogniFeatures)
                .speechLevel(speechLevel)
                .feedbackStyle(feedbackStyle)
                .accumulatedInsight(accumulatedInsight)
                .insightUpdatedAt(insightUpdatedAt)
                .build();
    }

    /**
     * 도메인 모델로부터 Entity를 생성한다.
     */
    public static UserProfileEntity fromDomain(UserProfile profile) {
        return UserProfileEntity.builder()
                .profileId(profile.getProfileId())
                .userId(profile.getUserId())
                .userFirstSentence(profile.getUserFirstSentence())
                .selfStrength(profile.getSelfStrength())
                .othersFeedback(profile.getOthersFeedback())
                .favoriteThing(profile.getFavoriteThing())
                .aiFirstSentence(profile.getAiFirstSentence())
                .firstMonsterId(profile.getFirstMonsterId())
                .firstCogniFeatures(profile.getFirstCogniFeatures())
                .speechLevel(profile.getSpeechLevel())
                .feedbackStyle(profile.getFeedbackStyle())
                .accumulatedInsight(profile.getAccumulatedInsight())
                .insightUpdatedAt(profile.getInsightUpdatedAt())
                .build();
    }
}
