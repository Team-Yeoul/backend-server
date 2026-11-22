package com.example.metame_backend.domain.user.application.port.in;

import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;

import java.util.UUID;

/**
 * 온보딩 관련 유스케이스 (인바운드 포트)
 */
public interface OnboardingUseCase {

    OnboardingResultResponse submitOnboarding(UUID userId, OnboardingRequest request);

    /** 온보딩 다시 하기. 새 답변으로 기존 온보딩 결과를 바꾼다. */
    OnboardingResultResponse restartOnboarding(UUID userId, OnboardingRequest request);

    OnboardingResultResponse getOnboardingResult(UUID userId);
}
