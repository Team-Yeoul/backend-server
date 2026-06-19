package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 사용자 도메인 모델.
 * <p>
 * 인프라스트럭처(JPA Entity)와 분리된 순수 도메인 객체.
 * 비즈니스 로직은 이 클래스에 집중되며, 영속성 관심사는 Entity가 담당한다.
 */
@Getter
@Builder
public class User {

    private final UUID userId;
    @With private final String email;
    @With private final String passwordHash;
    private final UserRole role;
    private final LocalDate birthDate;
    private final SubscriptionTier subscriptionTier;
    private final LocalDateTime createdAt;

    /**
     * 만 14세 이상인지 확인한다.
     */
    public boolean isAdult() {
        return isAdult(LocalDate.now());
    }

    public boolean isAdult(LocalDate referenceDate) {
        if (birthDate == null) {
            return false;
        }
        return !birthDate.plusYears(14).isAfter(referenceDate);
    }

    /**
     * 관리자 권한인지 확인한다.
     */
    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    /**
     * 프리미엄 이상 구독자인지 확인한다.
     */
    public boolean isPremiumOrHigher() {
        return subscriptionTier == SubscriptionTier.PREMIUM
                || subscriptionTier == SubscriptionTier.SUPER;
    }
}
