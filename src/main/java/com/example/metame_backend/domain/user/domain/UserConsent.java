package com.example.metame_backend.domain.user.domain;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 사용자의 동의 상태 한 건. (userId, type)마다 최신 상태 하나를 가지며, 변경 이력은 별도로 남는다.
 */
@Getter
@Builder
public class UserConsent {

    private final UUID userId;
    private final ConsentType type;
    private final boolean agreed;
    private final String termsVersion;
    private final LocalDateTime changedAt;

    public static UserConsent of(UUID userId, ConsentType type, boolean agreed, String termsVersion, LocalDateTime changedAt) {
        return UserConsent.builder()
                .userId(userId)
                .type(type)
                .agreed(agreed)
                .termsVersion(termsVersion)
                .changedAt(changedAt)
                .build();
    }
}
