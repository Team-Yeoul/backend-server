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
import com.example.metame_backend.domain.user.domain.OnboardingQuestionnaire;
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
import java.util.Comparator;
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
        return complete(userId, prepare(request), true);
    }

    /**
     * 온보딩 다시 하기. 답변이 검증된 뒤에만 기존 프로필을 지우고 새 답으로 바꾼다.
     * 검증이 실패하면 기존 온보딩 결과는 그대로 남는다. 정확도 기록은 이어서 쓴다.
     */
    @Override
    @Transactional
    public OnboardingResultResponse restartOnboarding(UUID userId, OnboardingRequest request) {
        if (!userRepository.existsById(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        Submission submission = prepare(request);
        userProfileRepository.deleteByUserId(userId);
        return complete(userId, submission, false);
    }

    // 답변을 프로필 텍스트와 필드로 정리한다. 두 경로(한 문장 소개, 밸런스 게임)와 v3 답변 중 하나로 제출해야 한다.
    private Submission prepare(OnboardingRequest request) {
        if (request.hasAnswers()) {
            if (request.answers().size() == OnboardingQuestionnaire.QUESTION_COUNT) {
                OnboardingQuestionnaire.validate(request.answers());
                return new Submission(
                        OnboardingQuestionnaire.toAnalysisText(request.answers()),
                        OnboardingQuestionnaire.sentence(request.answers()),
                        OnboardingQuestionnaire.selfStrength(request.answers()),
                        OnboardingQuestionnaire.othersFeedback(request.answers()),
                        null,
                        OnboardingQuestionnaire.style(request.answers()));
            }
            BalanceGame.validate(request.answers());
            return new Submission(
                    BalanceGame.toAnalysisText(request.answers()), null, null, null, null,
                    OnboardingStyle.fromBalanceAnswers(request.answers()));
        }
        requireText(request.myOneSentence(), "한 문장 소개");
        if (request.myOneSentence().strip().length() < MIN_ONBOARDING_SENTENCE_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "한 문장은 최소 %d자 이상이어야 합니다.".formatted(MIN_ONBOARDING_SENTENCE_LENGTH));
        }
        requireText(request.selfStrength(), "자신이 생각하는 강점");
        requireText(request.othersFeedback(), "다른 사람이 생각하는 나");
        requireText(request.favoriteThing(), "내가 좋아하는 것");
        String profileText = Stream.of(
                        request.myOneSentence(),
                        request.selfStrength(),
                        request.othersFeedback(),
                        request.favoriteThing())
                .map(String::strip)
                .collect(Collectors.joining("\n"));
        return new Submission(profileText, request.myOneSentence(), request.selfStrength(),
                request.othersFeedback(), request.favoriteThing(), null);
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "%s을(를) 입력해 주세요.".formatted(fieldName));
        }
    }

    // 첫 제출과 다시 하기가 같은 경로를 탄다. firstSubmission이면 정확도 기록을 처음 만든다.
    private OnboardingResultResponse complete(UUID userId, Submission submission, boolean firstSubmission) {
        // 배정할 몬스터가 없으면 AI 호출(문장 생성·패턴 분석) 전에 바로 실패시킨다.
        List<MirrorMonster> catalog = iconCatalog(userId);
        String aiFirstSentence = generateFirstSentence(userId, submission);
        CogniAssignment assignment = assignFirstCogni(userId, submission.profileText(), catalog);
        MirrorMonster firstCogni = assignment.monster();

        OnboardingStyle style = submission.fixedStyle() != null
                ? submission.fixedStyle()
                : resolveStyle(userId, submission.profileText());

        UserProfile profile = UserProfile.builder()
                .userId(userId)
                .userFirstSentence(submission.myOneSentence())
                .selfStrength(submission.selfStrength())
                .othersFeedback(submission.othersFeedback())
                .favoriteThing(submission.favoriteThing())
                .build()
                .withAiFirstSentence(aiFirstSentence)
                .withFirstMonsterId(firstCogni.getMonsterId())
                .withFirstCogniFeatures(assignment.reasons())
                .withSpeechLevel(style.speechLevel())
                .withFeedbackStyle(style.feedbackStyle());
        userProfileRepository.save(profile);

        BigDecimal accuracy = INITIAL_ACCURACY_PERCENT;
        if (firstSubmission) {
            accuracyLogRepository.save(AccuracyLog.builder()
                    .userId(userId)
                    .accuracyPercent(INITIAL_ACCURACY_PERCENT)
                    .xpDelta(0.0)
                    .maeDelta(0.0)
                    .scoreBasis(ScoreBasis.RECORD_DEPTH)
                    .build());
        } else {
            accuracy = accuracyLogRepository.findTopByUserIdOrderByCreatedAtDesc(userId)
                    .map(AccuracyLog::getAccuracyPercent)
                    .orElse(INITIAL_ACCURACY_PERCENT);
        }

        // 다시 하기는 새 포획을 주지 않는다. 다시 하기를 반복해 몬스터 횟수나 단계를 올리는 것을 막는다.
        if (firstSubmission) {
            captureMonster(userId, firstCogni);
        }

        log.info("Onboarding {}: userId={}, firstCogni={}", firstSubmission ? "submitted" : "restarted",
                userId, firstCogni.getMonsterCode());
        return OnboardingResultResponse.of(
                accuracy, aiFirstSentence, FirstCogniResponse.from(firstCogni, assignment.reasons()));
    }

    // 밸런스 게임과 v3 경로는 답변에서 말투를 정하고, 한 문장 소개 경로는 AI가 추측한다. 추측이 실패하면 기본값을 쓴다.
    private OnboardingStyle resolveStyle(UUID userId, String profileText) {
        try {
            OnboardingStyle guessed = aiGenerationPort.inferStyle(profileText);
            return OnboardingStyle.normalize(guessed.speechLevel(), guessed.feedbackStyle());
        } catch (RuntimeException e) {
            log.error("Onboarding style inference failed, using defaults: userId={}", userId, e);
            return OnboardingStyle.defaults();
        }
    }

    // AI 장애로 온보딩 자체가 롤백되면 사용자는 결과 조회에서 404만 받게 되므로, 실패 시 대체 문장으로 저장한다
    private String generateFirstSentence(UUID userId, Submission submission) {
        try {
            String sentence = aiGenerationPort.generateFirstSentence(new FirstSentenceInput(
                    submission.profileText(), submission.selfStrength(), submission.othersFeedback(),
                    submission.favoriteThing()));
            if (sentence != null && !sentence.isBlank()) {
                return sentence.strip();
            }
            log.error("Onboarding AI returned blank sentence, using fallback: userId={}", userId);
        } catch (RuntimeException e) {
            log.error("Onboarding AI generation failed, using fallback: userId={}", userId, e);
        }
        if (submission.selfStrength() != null && !submission.selfStrength().isBlank()) {
            return "나는 %s(을)를 강점으로 지닌 사람이다.".formatted(submission.selfStrength().strip());
        }
        return "나는 나를 알아가고 있는 사람이다.";
    }

    // 첫 코그니는 카탈로그 몬스터 중 하나로 항상 배정된다. AI 분석이 실패하거나 결과가 없으면 COMMON 중 무작위로 배정한다.
    // 후보는 아이콘 이미지가 있는 몬스터로 좁힌다(AI 분석 대상 목록도 같이 좁혀진다).
    private CogniAssignment assignFirstCogni(UUID userId, String analysisText, List<MirrorMonster> catalog) {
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

    // 첫 코그니 후보: 아이콘 이미지가 있는 카탈로그 몬스터. 하나도 없으면 그림 없는 몬스터로 대신하지 않고 실패한다.
    private List<MirrorMonster> iconCatalog(UUID userId) {
        List<MirrorMonster> catalog = CogniSelector.withIcon(mirrorMonsterRepository.findAll());
        if (catalog.isEmpty()) {
            // mirror_monsters.icon_url이 비어 있는지 확인해야 한다.
            log.error("Onboarding cogni assignment failed: no mirror monster has an icon. userId={}", userId);
            throw new BusinessException(ErrorCode.MIRROR_MONSTER_NOT_FOUND);
        }
        return catalog;
    }

    /** 제출 답변을 정리한 값. fixedStyle이 null이면 말투는 AI가 추측한다. */
    private record Submission(
            String profileText,
            String myOneSentence,
            String selfStrength,
            String othersFeedback,
            String favoriteThing,
            OnboardingStyle fixedStyle
    ) {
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
    @Transactional
    public OnboardingResultResponse getOnboardingResult(UUID userId) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));

        AccuracyLog latestLog = accuracyLogRepository
                .findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);

        BigDecimal accuracy = latestLog != null ? latestLog.getAccuracyPercent() : INITIAL_ACCURACY_PERCENT;
        FirstCogniResponse firstCogni = Optional.ofNullable(profile.getFirstMonsterId())
                .flatMap(mirrorMonsterRepository::findById)
                .map(monster -> CogniSelector.hasIcon(monster)
                        ? FirstCogniResponse.from(monster, profile.getFirstCogniFeatures())
                        : reassignFirstCogni(profile, monster))
                .orElse(null);
        return OnboardingResultResponse.of(accuracy, profile.getAiFirstSentence(), firstCogni);
    }

    /**
     * 아이콘 없는 몬스터가 첫 코그니로 배정된 기존 계정(아이콘 있는 몬스터만 배정하기 전에 온보딩한 계정)을 고친다.
     * 같은 분류에서 아이콘 있는 몬스터를 고르고(없으면 전체에서), 프로필을 바꾸고 도감에도 넣는다.
     * 같은 계정은 언제 조회해도 같은 몬스터를 고르도록 후보를 monsterId 순으로 정렬하고 userId로 정한 난수를 쓴다.
     * 동시에 조회해도 한 번만 바꾸고 한 번만 포획하도록 프로필을 잠그고 다시 읽은 뒤, 이미 바뀌었으면 그대로 돌려준다.
     * 근거 문구는 이전 몬스터에 대한 것이므로 비운다. 아이콘 있는 몬스터가 하나도 없으면 바꾸지 않는다.
     */
    private FirstCogniResponse reassignFirstCogni(UserProfile unlockedProfile, MirrorMonster previous) {
        UserProfile profile = userProfileRepository.findByUserIdForUpdate(unlockedProfile.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ONBOARDING_NOT_FOUND));
        if (!previous.getMonsterId().equals(profile.getFirstMonsterId())) {
            // 잠금을 기다리는 동안 다른 요청이 이미 다시 배정했다. 포획을 또 하지 않는다.
            return Optional.ofNullable(profile.getFirstMonsterId())
                    .flatMap(mirrorMonsterRepository::findById)
                    .map(monster -> FirstCogniResponse.from(monster, profile.getFirstCogniFeatures()))
                    .orElse(null);
        }

        List<MirrorMonster> catalog = CogniSelector.withIcon(mirrorMonsterRepository.findAll());
        if (catalog.isEmpty()) {
            log.error("First cogni has no icon and no replacement exists: userId={}, monster={}",
                    profile.getUserId(), previous.getMonsterCode());
            return FirstCogniResponse.from(previous, profile.getFirstCogniFeatures());
        }
        List<MirrorMonster> sameCategory = catalog.stream()
                .filter(monster -> monster.getCategory() == previous.getCategory())
                .toList();
        // findAll()은 순서를 보장하지 않으므로 정렬해야 같은 난수로 같은 몬스터가 골라진다.
        List<MirrorMonster> candidates = (sameCategory.isEmpty() ? catalog : sameCategory).stream()
                .sorted(Comparator.comparing(MirrorMonster::getMonsterId))
                .toList();
        MirrorMonster replacement = CogniSelector.select(
                Map.of(), candidates, new Random(profile.getUserId().hashCode()));

        userProfileRepository.save(profile.withFirstMonsterId(replacement.getMonsterId()).withFirstCogniFeatures(List.of()));
        captureMonster(profile.getUserId(), replacement);
        log.info("First cogni reassigned (previous had no icon): userId={}, {} -> {}",
                profile.getUserId(), previous.getMonsterCode(), replacement.getMonsterCode());
        return FirstCogniResponse.from(replacement, List.of());
    }
}
