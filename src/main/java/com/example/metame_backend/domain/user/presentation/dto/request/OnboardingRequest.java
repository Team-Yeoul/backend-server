package com.example.metame_backend.domain.user.presentation.dto.request;

import com.example.metame_backend.domain.user.domain.UserProfile;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

public record OnboardingRequest(
        // 선택 항목. "잘 모르겠습니다" 경로에서는 보내지 않는다. 보내는 경우 최소 글자 수는 서비스에서 검증한다.
        @Size(max = 200)
        String myOneSentence,

        @NotBlank @Size(min = 1, max = 200)
        String selfStrength,

        @NotBlank @Size(min = 1, max = 200)
        String othersFeedback,

        @NotBlank @Size(min = 1, max = 200)
        String favoriteThing,

        // TODO(answers): 질문 목록과 답변 형식 확정 후 검증·분석에 반영한다. 지금은 받기만 하고 사용하지 않는다.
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
}
