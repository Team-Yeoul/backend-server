package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.application.port.out.UserMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.UserMonster;
import com.example.metame_backend.domain.user.application.port.in.OnboardingUseCase;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.BalanceGame;
import com.example.metame_backend.domain.user.domain.CogniKeywordMatcher;
import com.example.metame_backend.domain.user.domain.CogniKeywords;
import com.example.metame_backend.domain.user.domain.OnboardingStyle;
import com.example.metame_backend.domain.user.domain.CogniSelector;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.domain.UserProfile;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.FirstCogniResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OnboardingService implements OnboardingUseCase {

    private static final BigDecimal INITIAL_ACCURACY_PERCENT = BigDecimal.valueOf(12);
    private static final int MIN_ONBOARDING_SENTENCE_LENGTH = 10;

    private final Random random = new Random();

    private final UserRepositoryPort userRepository;
    private final UserProfileRepositoryPort userProfileRepository;
    private final AccuracyLogRepositoryPort accuracyLogRepository;
    private final AIGenerationPort aiGenerationPort;
    private final MirrorMonsterRepositoryPort mirrorMonsterRepository;
    private final UserMonsterRepositoryPort userMonsterRepository;

    @Override
    @Transactional
    public OnboardingResultResponse submitOnboarding(UUID userId, OnboardingRequest request) {
        if (!userRepository.existsById(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (userProfileRepository.existsByUserId(userId)) {
            throw new BusinessException(ErrorCode.ONBOARDING_ALREADY_SUBMITTED);
        }
        String profileText = validateAndBuildProfileText(request);

        String aiFirstSentence = generateFirstSentence(userId, request, profileText);
        CogniAssignment assignment = assignFirstCogni(userId, profileText);
        MirrorMonster firstCogni = assignment.monster();

        OnboardingStyle style = resolveStyle(userId, request, profileText);

        UserProfile profile = request.toDomain(userId)
                .withAiFirstSentence(aiFirstSentence)
                .withFirstMonsterId(firstCogni.getMonsterId())
                .withFirstCogniFeatures(assignment.reasons())
                .withSpeechLevel(style.speechLevel())
                .withFeedbackStyle(style.feedbackStyle());
        userProfileRepository.save(profile);

        AccuracyLog accuracyLog = AccuracyLog.builder()
                .userId(userId)
                .accuracyPercent(INITIAL_ACCURACY_PERCENT)
                .xpDelta(0.0)
                .maeDelta(0.0)
                .scoreBasis(ScoreBasis.RECORD_DEPTH)
                .build();
        accuracyLogRepository.save(accuracyLog);

        captureMonster(userId, firstCogni);

        log.info("Onboarding submitted: userId={}, firstCogni={}", userId, firstCogni.getMonsterCode());
        return OnboardingResultResponse.of(
                INITIAL_ACCURACY_PERCENT, aiFirstSentence, FirstCogniResponse.from(firstCogni, assignment.reasons()));
    }

    // 두 경로 중 하나로 제출해야 한다. 밸런스 게임 답변이 있으면 그 경로, 없으면 한 문장 소개 경로다.
    private String validateAndBuildProfileText(OnboardingRequest request) {
        if (request.hasAnswers()) {
            BalanceGame.validate(request.answers());
            return BalanceGame.toAnalysisText(request.answers());
        }
        requireText(request.myOneSentence(), "한 문장 소개");
        if (request.myOneSentence().strip().length() < MIN_ONBOARDING_SENTENCE_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "한 문장은 최소 %d자 이상이어야 합니다.".formatted(MIN_ONBOARDING_SENTENCE_LENGTH));
        }
        requireText(request.selfStrength(), "자신이 생각하는 강점");
        requireText(request.othersFeedback(), "다른 사람이 생각하는 나");
        requireText(request.favoriteThing(), "내가 좋아하는 것");
        return Stream.of(
                        request.myOneSentence(),
                        request.selfStrength(),
                        request.othersFeedback(),
                        request.favoriteThing())
                .map(String::strip)
                .collect(Collectors.joining("\n"));
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "%s을(를) 입력해 주세요.".formatted(fieldName));
        }
    }

    // 밸런스 게임 경로는 말투 답변을 그대로 쓰고, 한 문장 소개 경로는 AI가 추측한다. 추측이 실패하면 기본값을 쓴다.
    private OnboardingStyle resolveStyle(UUID userId, OnboardingRequest request, String profileText) {
        if (request.hasAnswers()) {
            return OnboardingStyle.fromBalanceAnswers(request.answers());
        }
        try {
            OnboardingStyle guessed = aiGenerationPort.inferStyle(profileText);
            return OnboardingStyle.normalize(guessed.speechLevel(), guessed.feedbackStyle());
        } catch (RuntimeException e) {
            log.error("Onboarding style inference failed, using defaults: userId={}", userId, e);
            return OnboardingStyle.defaults();
        }
    }

    // AI 장애로 온보딩 자체가 롤백되면 사용자는 결과 조회에서 404만 받게 되므로, 실패 시 대체 문장으로 저장한다
    private String generateFirstSentence(UUID userId, OnboardingRequest request, String profileText) {
        try {
            String sentence = aiGenerationPort.generateFirstSentence(new FirstSentenceInput(
                    profileText, request.selfStrength(), request.othersFeedback(), request.favoriteThing()));
            if (sentence != null && !sentence.isBlank()) {
                return sentence.strip();
            }
            log.error("Onboarding AI returned blank sentence, using fallback: userId={}", userId);
        } catch (RuntimeException e) {
            log.error("Onboarding AI generation failed, using fallback: userId={}", userId, e);
        }
        if (request.selfStrength() != null && !request.selfStrength().isBlank()) {
            return "나는 %s(을)를 강점으로 지닌 사람이다.".formatted(request.selfStrength().strip());
        }
        return "나는 나를 알아가고 있는 사람이다.";
    }

    // 첫 코그니는 카탈로그 몬스터 중 하나로 항상 배정된다. AI 분석이 실패하거나 결과가 없으면 COMMON 중 무작위로 배정한다.
    private CogniAssignment assignFirstCogni(UUID userId, String analysisText) {
        List<MirrorMonster> catalog = mirrorMonsterRepository.findAll();
        Map<String, String> catalogDescriptions = catalog.stream().collect(Collectors.toMap(
                monster -> monster.getMonsterCode().name(),
                MirrorMonster::getMonsterDescription,
                (first, second) -> first,
                LinkedHashMap::new));

        List<PatternDetection> detections;
        try {
            detections = aiGenerationPort.detectPatterns(analysisText, catalogDescriptions);
        } catch (RuntimeException e) {
            log.error("Onboarding cogni analysis failed, assigning randomly: userId={}", userId, e);
            detections = List.of();
        }

        // 1단계: AI가 감지한 패턴. 2단계: 단어 매칭. 3단계: COMMON 무작위(CogniSelector가 처리).
        if (!detections.isEmpty()) {
            Map<String, Integer> tagCounts = detections.stream()
                    .collect(Collectors.groupingBy(PatternDetection::tag, LinkedHashMap::new, Collectors.summingInt(detection -> 1)));
            MirrorMonster monster = CogniSelector.select(tagCounts, catalog, random);
            List<String> reasons = detections.stream()
                    .filter(detection -> detection.tag().equals(monster.getMonsterCode().name()))
                    .map(PatternDetection::reason)
                    .filter(reason -> !reason.isBlank())
                    .toList();
            return new CogniAssignment(monster, reasons);
        }

        CogniKeywordMatcher.Match keywordMatch = CogniKeywordMatcher.match(analysisText, CogniKeywords.TABLE);
        if (!keywordMatch.isEmpty()) {
            MirrorMonster monster = CogniSelector.select(keywordMatch.counts(), catalog, random);
            List<String> reasons = keywordMatch.reasons().getOrDefault(monster.getMonsterCode().name(), List.of());
            return new CogniAssignment(monster, reasons);
        }

        MirrorMonster monster = CogniSelector.select(Map.of(), catalog, random);
        return new CogniAssignment(monster, List.of());
    }

    private record CogniAssignment(MirrorMonster monster, List<String> reasons) {
    }

    private void captureMonster(UUID userId, MirrorMonster monster) {
        Optional<UserMonster> existing = userMonsterRepository.findByUserIdAndMonsterId(userId, monster.getMonsterId());
        UserMonster captured = UserMonster.capture(
                existing.map(UserMonster::getUserMonsterId).orElse(null),
                userId,
                monster.getMonsterId(),
                existing.map(UserMonster::getMonsterCount).orElse(0L),
                monster);
        userMonsterRepository.save(captured);
    }

    @Override
    public OnboardingResultResponse getOnboardingResult(UUID userId) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));

        AccuracyLog latestLog = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);

        BigDecimal accuracy = latestLog != null ? latestLog.getAccuracyPercent() : INITIAL_ACCURACY_PERCENT;
        FirstCogniResponse firstCogni = Optional.ofNullable(profile.getFirstMonsterId())
                .flatMap(mirrorMonsterRepository::findById)
                .map(monster -> FirstCogniResponse.from(monster, profile.getFirstCogniFeatures()))
                .orElse(null);
        return OnboardingResultResponse.of(accuracy, profile.getAiFirstSentence(), firstCogni);
    }
}
