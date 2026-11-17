package com.example.metame_backend.domain.user.application.port.in;

import com.example.metame_backend.domain.user.presentation.dto.request.ConsentAgreement;
import com.example.metame_backend.domain.user.presentation.dto.response.ConsentsResponse;

import java.util.List;
import java.util.UUID;

/**
 * 동의 관련 유스케이스 (인바운드 포트)
 */
public interface ConsentUseCase {

    ConsentsResponse getMyConsents(UUID userId);

    ConsentsResponse updateMyConsents(UUID userId, List<ConsentAgreement> consents);

    /** 가입 시 받은 동의를 기록한다. 필수 동의가 빠져 있으면 CONSENT_REQUIRED. */
    void recordSignupConsents(UUID userId, List<ConsentAgreement> consents);

    /** 민감정보 처리 동의가 현재 유효하지 않으면 SENSITIVE_CONSENT_REQUIRED. */
    void requireSensitiveConsent(UUID userId);
}
