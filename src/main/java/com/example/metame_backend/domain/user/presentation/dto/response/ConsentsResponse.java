package com.example.metame_backend.domain.user.presentation.dto.response;

import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * API 스키마: ConsentsResponse (User_Aggregate/Response)
 * 모든 동의 종류를 항상 돌려준다. 기록이 없는 종류는 agreed=false, changed_at=null이다.
 * sensitive_info는 앱이 민감정보 동의 화면을 그리는 데 쓰는 요약이다.
 */
public record ConsentsResponse(
        String termsVersion,
        List<ConsentItem> consents,
        SensitiveInfo sensitiveInfo
) {

    public static ConsentsResponse of(String termsVersion, List<UserConsent> current, LocalDateTime deletionScheduledAt) {
        Map<ConsentType, UserConsent> byType = current.stream()
                .collect(Collectors.toMap(UserConsent::getType, Function.identity()));
        List<ConsentItem> items = Arrays.stream(ConsentType.values())
                .map(type -> ConsentItem.of(type, byType.get(type)))
                .toList();
        return new ConsentsResponse(termsVersion, items,
                SensitiveInfo.of(byType.get(ConsentType.SENSITIVE), deletionScheduledAt));
    }

    public record ConsentItem(
            ConsentType consentType,
            boolean agreed,
            boolean requiredForAccount,
            LocalDateTime changedAt,
            String termsVersion
    ) {
        static ConsentItem of(ConsentType type, UserConsent consent) {
            if (consent == null) {
                return new ConsentItem(type, false, type.isRequiredForAccount(), null, null);
            }
            return new ConsentItem(type, consent.isAgreed(), type.isRequiredForAccount(),
                    consent.getChangedAt(), consent.getTermsVersion());
        }
    }

    /**
     * 민감정보 동의 요약. deletion_scheduled_at은 1개월 보관 후 파기 예정 시각이며, 예약이 없으면 null이다.
     */
    public record SensitiveInfo(
            boolean agreed,
            LocalDateTime agreedAt,
            String version,
            LocalDateTime deletionScheduledAt
    ) {
        static SensitiveInfo of(UserConsent sensitive, LocalDateTime deletionScheduledAt) {
            if (sensitive == null) {
                return new SensitiveInfo(false, null, null, deletionScheduledAt);
            }
            return new SensitiveInfo(sensitive.isAgreed(), sensitive.getChangedAt(),
                    sensitive.getTermsVersion(), deletionScheduledAt);
        }
    }
}
