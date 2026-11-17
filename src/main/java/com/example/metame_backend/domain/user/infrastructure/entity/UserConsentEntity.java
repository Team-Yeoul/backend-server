package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 동의 현재 상태. (user_id, consent_type)이 PK이며 종류별 최신 한 건만 둔다.
 */
@Entity
@Table(name = "user_consents")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserConsentEntity {

    @EmbeddedId
    private Key id;

    @Column(name = "agreed", nullable = false)
    private boolean agreed;

    @Column(name = "terms_version", nullable = false, length = 20)
    private String termsVersion;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    public UserConsent toDomain() {
        return UserConsent.of(id.userId, id.consentType, agreed, termsVersion, changedAt);
    }

    public static UserConsentEntity fromDomain(UserConsent consent) {
        return UserConsentEntity.builder()
                .id(new Key(consent.getUserId(), consent.getType()))
                .agreed(consent.isAgreed())
                .termsVersion(consent.getTermsVersion())
                .changedAt(consent.getChangedAt())
                .build();
    }

    @Embeddable
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {

        @Column(name = "user_id", nullable = false, columnDefinition = "uuid")
        private UUID userId;

        @Enumerated(EnumType.STRING)
        @Column(name = "consent_type", nullable = false, length = 20)
        private ConsentType consentType;
    }
}
