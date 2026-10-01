package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.in.OnboardingUseCase;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.domain.UserProfile;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OnboardingService implements OnboardingUseCase {

    private static final BigDecimal INITIAL_ACCURACY_PERCENT = BigDecimal.valueOf(12);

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

        String aiFirstSentence = generateFirstSentence(userId, request);

        UserProfile profile = request.toDomain(userId).withAiFirstSentence(aiFirstSentence);
        userProfileRepository.save(profile);

        AccuracyLog accuracyLog = AccuracyLog.builder()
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

    // AI 장애로 온보딩 자체가 롤백되면 사용자는 결과 조회에서 404만 받게 되므로, 실패 시 대체 문장으로 저장한다
    private String generateFirstSentence(UUID userId, OnboardingRequest request) {
        try {
            String sentence = aiGenerationPort.generateFirstSentence(
                    request.selfStrength(),
                    request.othersFeedback(),
                    request.favoriteThing()
            );
            if (sentence != null && !sentence.isBlank()) {
                return sentence.strip();
            }
            log.error("Onboarding AI returned blank sentence, using fallback: userId={}", userId);
        } catch (RuntimeException e) {
            log.error("Onboarding AI generation failed, using fallback: userId={}", userId, e);
        }
        return "나는 %s(을)를 강점으로 지닌 사람이다.".formatted(request.selfStrength().strip());
    }

    @Override
    public OnboardingResultResponse getOnboardingResult(UUID userId) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));

        AccuracyLog latestLog = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);

        BigDecimal accuracy = latestLog != null ? latestLog.getAccuracyPercent() : INITIAL_ACCURACY_PERCENT;
        return OnboardingResultResponse.of(accuracy, profile.getAiFirstSentence());
    }
}
