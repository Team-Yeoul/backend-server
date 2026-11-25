package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.UserProfile;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

/**
 * 온보딩 요청. 두 경로 중 하나로 제출한다.
 * <ul>
 *   <li>한 문장 소개 가능: {@code my_one_sentence}(10자 이상), {@code self_strength}, {@code others_feedback}, {@code favorite_thing}</li>
 *   <li>답변: {@code answers}. 키 "1"~"10"이면 온보딩 v3 10문항, "1"~"8"이면 밸런스 게임 8문항</li>
 * </ul>
 * 필수 여부와 형식은 서비스에서 검증한다.
 */
public record OnboardingRequest(
        @Size(max = 200)
        String myOneSentence,

        @Size(max = 200)
        String selfStrength,

        @Size(max = 200)
        String othersFeedback,

        @Size(max = 200)
        String favoriteThing,

        @Size(max = 10)
        Map<String, Object> answers
) {
    public UserProfile toDomain(UUID userId) {
        return UserProfile.builder()
                .userId(userId)
                .userFirstSentence(myOneSentence)
                .selfStrength(selfStrength)
                .othersFeedback(othersFeedback)
                .favoriteThing(favoriteThing)
                .build();
    }

    public boolean hasAnswers() {
        return answers != null && !answers.isEmpty();
    }
}
