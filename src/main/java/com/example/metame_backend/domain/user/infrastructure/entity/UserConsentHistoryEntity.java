package com.example.metame_backend.domain.user.infrastructure.entity;

import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 동의 변경 이력. 상태가 바뀔 때마다 한 건씩 추가하며 수정하거나 지우지 않는다.
 */
@Entity
@Table(name = "user_consent_histories")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserConsentHistoryEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "history_id", updatable = false, nullable = false)
    private UUID historyId;

    @Column(name = "user_id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consent_type", nullable = false, updatable = false, length = 20)
    private ConsentType consentType;

    @Column(name = "agreed", nullable = false, updatable = false)
    private boolean agreed;

    @Column(name = "terms_version", nullable = false, updatable = false, length = 20)
    private String termsVersion;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private LocalDateTime changedAt;

    public static UserConsentHistoryEntity fromDomain(UserConsent consent) {
        return UserConsentHistoryEntity.builder()
                .userId(consent.getUserId())
                .consentType(consent.getType())
                .agreed(consent.isAgreed())
                .termsVersion(consent.getTermsVersion())
                .changedAt(consent.getChangedAt())
                .build();
    }
}
