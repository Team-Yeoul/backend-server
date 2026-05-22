package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.OnboardingUseCase;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OnboardingService implements OnboardingUseCase {

    private static final int INITIAL_ACCURACY_PERCENT = 12;

    private final UserRepositoryPort userRepository;
    private final UserProfileRepositoryPort userProfileRepository;
    private final AccuracyLogRepositoryPort accuracyLogRepository;
    private final AIGenerationPort aiGenerationPort;

    @Override
    @Transactional
    public OnboardingResultResponse submitOnboarding(UUID userId, OnboardingRequest request) {
        if (!userRepository.existsById(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (userProfileRepository.existsByUserId(userId)) {
            throw new BusinessException(ErrorCode.ONBOARDING_ALREADY_SUBMITTED);
        }

        // AI 첫 문장 생성 (AIGenerationPort를 통한 DIP 준수)
        String aiFirstSentence = aiGenerationPort.generateFirstSentence(
                request.selfStrength(),
                request.othersFeedback(),
                request.favoriteThing()
        );

        // 프로필 저장
        UserProfileEntity profile = request.toEntity(userId);
        profile.updateAiFirstSentence(aiFirstSentence);
        userProfileRepository.save(profile);

        // 초기 정확도 로그 생성
        AccuracyLogEntity accuracyLog = AccuracyLogEntity.builder()
                .userId(userId)
                .accuracyPercent(INITIAL_ACCURACY_PERCENT)
                .xpDelta(0.0)
                .maeDelta(0.0)
                .scoreBasis(ScoreBasis.RECORD_DEPTH)
                .build();
        accuracyLogRepository.save(accuracyLog);

        log.info("Onboarding submitted: userId={}", userId);

        return OnboardingResultResponse.of(INITIAL_ACCURACY_PERCENT, aiFirstSentence);
    }

    @Override
    public OnboardingResultResponse getOnboardingResult(UUID userId) {
        UserProfileEntity profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));

        AccuracyLogEntity latestLog = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);

        int accuracy = latestLog != null ? latestLog.getAccuracyPercent() : INITIAL_ACCURACY_PERCENT;

        return OnboardingResultResponse.of(accuracy, profile.getAiFirstSentence());
    }
}
