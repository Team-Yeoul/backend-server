package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.application.port.out.ConsentRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NotificationSettingsRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.SensitiveDataErasurePort;
import com.example.metame_backend.domain.user.application.port.out.SensitiveDeletionSchedulePort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.NotificationSettings;
import com.example.metame_backend.domain.user.domain.SensitiveDeletionMode;
import com.example.metame_backend.domain.user.domain.SensitiveDeletionSchedule;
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

    /** 민감정보를 삭제 유예(보관 후 삭제)로 철회했을 때 보관하는 기간(개월). */
    public static final int DELAYED_DELETION_MONTHS = 1;

    /** 민감정보 동의 API로만 바꿀 수 있는 종류. 일반 동의 변경 API에서는 거부한다. */
    private static final Set<ConsentType> SENSITIVE_ONLY_TYPES = EnumSet.of(ConsentType.SENSITIVE, ConsentType.DELAYED_DELETION);

    private final ConsentRepositoryPort consentRepository;
    private final NotificationSettingsRepositoryPort notificationSettingsRepository;
    private final SensitiveDataErasurePort sensitiveDataErasure;
    private final SensitiveDeletionSchedulePort deletionSchedulePort;
    private final UserRepositoryPort userRepository;

    @Override
    public ConsentsResponse getMyConsents(UUID userId) {
        LocalDateTime scheduledAt = deletionSchedulePort.findByUserId(userId)
                .map(SensitiveDeletionSchedule::executeAt)
                .orElse(null);
        return ConsentsResponse.of(TermsResponse.CURRENT_VERSION, consentRepository.findAllByUserId(userId), scheduledAt);
    }

    @Override
    @Transactional
    public ConsentsResponse updateMyConsents(UUID userId, List<ConsentAgreement> consents) {
        Map<ConsentType, Boolean> requested = toRequestedMap(consents);
        if (requested.keySet().stream().anyMatch(SENSITIVE_ONLY_TYPES::contains)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "민감정보 동의는 /v1/users/me/consents/sensitive-info로 변경해 주세요.");
        }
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
        return getMyConsents(userId);
    }

    /**
     * 민감정보 동의를 동의하거나 철회한다. 철회는 즉시 파기(IMMEDIATE)와 1개월 보관 후 파기(DELAYED) 중 하나다.
     * 철회하는 동안에는 기록·AI 기능이 서버에서 403으로 막힌다(SENSITIVE 동의가 없으므로).
     */
    @Override
    @Transactional
    public ConsentsResponse updateSensitiveInfo(UUID userId, SensitiveInfoChange change) {
        lockUserConsentState(userId);
        if (!TermsResponse.CURRENT_VERSION.equals(change.version())) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "약관 버전이 현재 버전(%s)과 다릅니다.".formatted(TermsResponse.CURRENT_VERSION));
        }
        LocalDateTime now = LocalDateTime.now();

        if (change.agreed()) {
            save(userId, ConsentType.SENSITIVE, true, now);
            cancelDelayedDeletion(userId, now);
            return getMyConsents(userId);
        }

        if (change.deletionMode() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "철회 방식(IMMEDIATE 또는 DELAYED)을 골라 주세요.");
        }
        if (change.deletionMode() == SensitiveDeletionMode.IMMEDIATE) {
            save(userId, ConsentType.SENSITIVE, false, now);
            cancelDelayedDeletion(userId, now);
            sensitiveDataErasure.eraseSensitiveData(userId);
            return getMyConsents(userId);
        }

        // DELAYED: 보관 동의가 있어야 예약 삭제를 건다.
        if (!change.delayedDeletionConsent()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "보관 후 삭제를 고르려면 %d개월 보관에 동의해야 합니다.".formatted(DELAYED_DELETION_MONTHS));
        }
        save(userId, ConsentType.SENSITIVE, false, now);
        save(userId, ConsentType.DELAYED_DELETION, true, now);
        // 이미 예약이 있으면 처음 예약한 시각을 유지한다. 철회를 반복해서 보관 기간을 늘릴 수 없게 한다.
        if (deletionSchedulePort.findByUserId(userId).isEmpty()) {
            deletionSchedulePort.save(new SensitiveDeletionSchedule(
                    userId, now, now.plusMonths(DELAYED_DELETION_MONTHS)));
        }
        return getMyConsents(userId);
    }

    /** 보관 기간이 끝난 예약 민감정보를 사용자 한 명 단위로 파기한다. 실행했으면 true. */
    @Transactional
    public boolean executeDueSensitiveDeletion(UUID userId, LocalDateTime now) {
        // 재동의와 같은 잠금을 잡고 다시 확인한다. 잠금 전에 본 상태로 파기하면 재동의 직후 데이터를 지울 수 있다.
        lockUserConsentState(userId);
        Optional<SensitiveDeletionSchedule> schedule = deletionSchedulePort.findByUserId(userId);
        if (schedule.isEmpty() || schedule.get().executeAt().isAfter(now)) {
            return false;
        }
        if (hasSensitiveConsent(userId)) {
            deletionSchedulePort.deleteByUserId(userId);
            return false;
        }
        sensitiveDataErasure.eraseSensitiveData(userId);
        deletionSchedulePort.deleteByUserId(userId);
        save(userId, ConsentType.DELAYED_DELETION, false, now);
        return true;
    }

    public List<UUID> findDueSensitiveDeletionUserIds(LocalDateTime now) {
        return deletionSchedulePort.findUserIdsDueBefore(now);
    }

    @Override
    @Transactional
    public void recordSignupConsents(UUID userId, List<ConsentAgreement> consents) {
        Map<ConsentType, Boolean> requested = toRequestedMap(consents);
        if (requested.containsKey(ConsentType.DELAYED_DELETION)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "보관 동의는 가입 시 보낼 수 없습니다.");
        }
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

    /** 철회된 동의 이력과 현재 상태 중 보관 기간이 지난 것을 지운다. 기준 시각은 호출한 쪽이 정한다. */
    @Transactional
    public int purgeExpiredWithdrawals(LocalDateTime now) {
        return consentRepository.purgeWithdrawnBefore(now.minusYears(WITHDRAWN_RETENTION_YEARS));
    }

    @Override
    public boolean hasSensitiveConsent(UUID userId) {
        return consentRepository.findByUserIdAndType(userId, ConsentType.SENSITIVE)
                .map(UserConsent::isAgreed)
                .orElse(false);
    }

    @Override
    public void requireSensitiveConsent(UUID userId) {
        if (!hasSensitiveConsent(userId)) {
            throw new BusinessException(ErrorCode.SENSITIVE_CONSENT_REQUIRED);
        }
    }

    // 사용자 행을 잠가 동의 변경과 파기 실행을 직렬화한다. 행은 계정마다 항상 있으므로 설정 행 유무와 무관하게 잠긴다.
    private void lockUserConsentState(UUID userId) {
        userRepository.findByIdForUpdate(userId);
    }

    // 동의하면 예약 삭제를 취소한다. 보관 중이던 데이터는 그대로 남는다.
    private void cancelDelayedDeletion(UUID userId, LocalDateTime now) {
        boolean scheduled = deletionSchedulePort.findByUserId(userId).isPresent();
        if (scheduled) {
            deletionSchedulePort.deleteByUserId(userId);
        }
        Optional<UserConsent> delayed = consentRepository.findByUserIdAndType(userId, ConsentType.DELAYED_DELETION);
        if (delayed.isPresent() && delayed.get().isAgreed()) {
            save(userId, ConsentType.DELAYED_DELETION, false, now);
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
