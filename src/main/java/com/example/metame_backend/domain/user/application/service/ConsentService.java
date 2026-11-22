package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.application.port.out.ConsentRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.SensitiveDataErasurePort;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.domain.UserConsent;
import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.response.ConsentsResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.TermsResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConsentService implements ConsentUseCase {

    /** 철회된 동의의 이력을 보관하는 기간(년). 동의를 증명할 수 있도록 철회 후 3년 동안만 남기고 지운다. */
    public static final int WITHDRAWN_RETENTION_YEARS = 3;

    private final ConsentRepositoryPort consentRepository;
    private final NotificationSettingsRepositoryPort notificationSettingsRepository;
    private final SensitiveDataErasurePort sensitiveDataErasure;

    @Override
    public ConsentsResponse getMyConsents(UUID userId) {
        return ConsentsResponse.of(TermsResponse.CURRENT_VERSION, consentRepository.findAllByUserId(userId));
    }

    @Override
    @Transactional
    public ConsentsResponse updateMyConsents(UUID userId, List<ConsentAgreement> consents) {
        Map<ConsentType, Boolean> requested = toRequestedMap(consents);
        // 필수 동의는 철회할 수 없다. 검사를 모두 마친 뒤에 저장해 일부만 바뀌는 일을 막는다.
        for (Map.Entry<ConsentType, Boolean> entry : requested.entrySet()) {
            if (!entry.getValue() && entry.getKey().isRequiredForAccount()) {
                throw new BusinessException(ErrorCode.CONSENT_WITHDRAW_NOT_ALLOWED);
            }
        }

        Map<ConsentType, UserConsent> current = currentByType(userId);
        LocalDateTime now = LocalDateTime.now();
        requested.forEach((type, agreed) -> {
            UserConsent existing = current.get(type);
            boolean unchanged = existing != null
                    && existing.isAgreed() == agreed
                    && TermsResponse.CURRENT_VERSION.equals(existing.getTermsVersion());
            if (!unchanged) {
                save(userId, type, agreed, now);
            }
        });
        if (Boolean.FALSE.equals(requested.get(ConsentType.SENSITIVE))) {
            // 민감정보 동의를 철회하면 기록·AI 분석·AI 대화를 즉시 파기한다(개인정보 보호법 제37조 제3항: 지체 없이 파기).
            sensitiveDataErasure.eraseSensitiveData(userId);
        }
        return getMyConsents(userId);
    }

    @Override
    @Transactional
    public void recordSignupConsents(UUID userId, List<ConsentAgreement> consents) {
        Map<ConsentType, Boolean> requested = toRequestedMap(consents);
        Set<ConsentType> missing = EnumSet.noneOf(ConsentType.class);
        for (ConsentType type : ConsentType.values()) {
            if (type.isRequiredForAccount() && !Boolean.TRUE.equals(requested.get(type))) {
                missing.add(type);
            }
        }
        if (!missing.isEmpty()) {
            throw new BusinessException(ErrorCode.CONSENT_REQUIRED);
        }
        LocalDateTime now = LocalDateTime.now();
        requested.forEach((type, agreed) -> save(userId, type, agreed, now));
    }

    /** 철회 후 보관 기간이 지난 동의 이력과 현재 상태를 지운다. 기준 시각은 호출한 쪽이 정한다. */
    @Transactional
    public int purgeExpiredWithdrawals(LocalDateTime now) {
        return consentRepository.purgeWithdrawnBefore(now.minusYears(WITHDRAWN_RETENTION_YEARS));
    }

    @Override
    public void requireSensitiveConsent(UUID userId) {
        boolean agreed = consentRepository.findByUserIdAndType(userId, ConsentType.SENSITIVE)
                .map(UserConsent::isAgreed)
                .orElse(false);
        if (!agreed) {
            throw new BusinessException(ErrorCode.SENSITIVE_CONSENT_REQUIRED);
        }
    }

    // 같은 종류가 두 번 들어오면 요청을 거부한다. 어느 값을 따를지 정할 수 없기 때문이다.
    private Map<ConsentType, Boolean> toRequestedMap(List<ConsentAgreement> consents) {
        if (consents == null || consents.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "동의 항목을 하나 이상 보내 주세요.");
        }
        Map<ConsentType, Boolean> requested = consents.stream().collect(Collectors.toMap(
                ConsentAgreement::consentType,
                ConsentAgreement::agreed,
                (first, second) -> {
                    throw new BusinessException(ErrorCode.VALIDATION_FAILED, "같은 동의 항목은 한 번만 보낼 수 있습니다.");
                },
                () -> new java.util.EnumMap<>(ConsentType.class)));
        return requested;
    }

    private Map<ConsentType, UserConsent> currentByType(UUID userId) {
        return consentRepository.findAllByUserId(userId).stream()
                .collect(Collectors.toMap(UserConsent::getType, Function.identity()));
    }

    private void save(UUID userId, ConsentType type, boolean agreed, LocalDateTime now) {
        consentRepository.save(UserConsent.of(userId, type, agreed, TermsResponse.CURRENT_VERSION, now));
        if (type == ConsentType.MARKETING) {
            syncMarketingSetting(userId, agreed);
        }
    }

    // 알림 설정의 marketing_consent와 같은 값을 가리키므로 함께 맞춘다.
    private void syncMarketingSetting(UUID userId, boolean agreed) {
        Optional<NotificationSettings> existing = notificationSettingsRepository.findByUserId(userId);
        NotificationSettings base = existing.orElseGet(() -> NotificationSettings.defaultFor(userId));
        notificationSettingsRepository.save(base.update(
                base.isPushEnabled(), base.getDailyQuestionTime(), base.getTimezone(), agreed));
    }
}
