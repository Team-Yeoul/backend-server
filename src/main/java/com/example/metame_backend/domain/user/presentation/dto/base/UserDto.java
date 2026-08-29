package com.example.metame_backend.domain.user.presentation.dto.base;

import com.example.metame_backend.domain.user.domain.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record UserDto(
        UUID userId,
        String email,
        String username,
        String role,
        LocalDate birthDate,
        String subscriptionTier,
        LocalDateTime createdAt
) {
    // 구독 등급은 SUBSCRIPTIONS/SUBSCRIPTION_PLANS가 소유하는 값(ERD 기준)이라 User 도메인엔 없음.
    // 결제 도메인이 아직 없어 지금은 항상 FREE로 응답 — 구현되면 활성 구독의 plan_code 조회로 교체
    private static final String SUBSCRIPTION_TIER_PLACEHOLDER = "FREE";

    public static UserDto from(User user) {
        return new UserDto(
                user.getUserId(),
                user.getEmail(),
                user.getUsername(),
                user.getRole().name(),
                user.getBirthDate(),
                SUBSCRIPTION_TIER_PLACEHOLDER,
                user.getCreatedAt()
        );
    }
}
