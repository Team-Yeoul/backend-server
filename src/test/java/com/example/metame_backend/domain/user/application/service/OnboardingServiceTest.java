package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterRepository;
import com.example.metame_backend.domain.objective.support.FakeUserMonsterRepository;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.PatternDetection;
import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserProfile;
import com.example.metame_backend.domain.user.domain.OnboardingStyle;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.ai_client.StubAIGenerationClient;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.presentation.dto.response.OnboardingResultResponse;
import com.example.metame_backend.domain.user.support.FakeAccuracyLogRepository;
import com.example.metame_backend.domain.user.support.FakeUserProfileRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("OnboardingService 단위 테스트")
class OnboardingServiceTest {

    private FakeUserRepository userRepository;
    private FakeUserProfileRepository userProfileRepository;
    private FakeAccuracyLogRepository accuracyLogRepository;
    private FakeMirrorMonsterRepository mirrorMonsterRepository;
    private FakeUserMonsterRepository userMonsterRepository;
    private TestCogniAi cogniAi;
    private OnboardingService onboardingService;

    private UUID testUserId;
    private OnboardingRequest testRequest;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        userProfileRepository = new FakeUserProfileRepository();
        accuracyLogRepository = new FakeAccuracyLogRepository();
        mirrorMonsterRepository = new FakeMirrorMonsterRepository();
        userMonsterRepository = new FakeUserMonsterRepository(mirrorMonsterRepository);
        mirrorMonsterRepository.save(monster(MonsterCode.EXTERNAL_BLAME));
        mirrorMonsterRepository.save(monster(MonsterCode.SELF_BLAME));
        mirrorMonsterRepository.save(monster(MonsterCode.PROCRASTINATION));
        cogniAi = new TestCogniAi();

        onboardingService = newService(cogniAi);

        testUserId = UUID.randomUUID();
        testRequest = new OnboardingRequest(
                "나는 성장하는 사람이다 정말로",
                "문제 해결 능력",
                "침착하다",
                "코딩",
                null
        );
    }

    private OnboardingRequest balanceRequest() {
        return new OnboardingRequest(null, null, null, null, Map.of(
                "1", "꽤 알아요",
                "2", List.of("감정이 움직이는 패턴"),
                "3", List.of("계획은 세우는데 실행이 어려워요"),
                "4", "편안한 존댓말",
                "5", "근거 중심형",
                "6", List.of("무언가를 만들 때"),
                "7", List.of("자기 전, 하루를 돌아보며"),
                "8", "나의 강점"));
    }

    private OnboardingService newService(AIGenerationPort ai) {
        return new OnboardingService(
                userRepository, userProfileRepository, accuracyLogRepository, ai,
                mirrorMonsterRepository, userMonsterRepository);
    }

    private MirrorMonster monster(MonsterCode code) {
        return MirrorMonster.builder()
                .monsterCode(code)
                .stageTitles(Map.of("1", "테스트 칭호", "2", "두번째 칭호"))
                .monsterDescription("설명 " + code.name())
                .category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1)
                .activeness((short) 0)
                .universality((short) 2)
                .maturity((short) 0)
                .baseRarityScore((short) 1)
                .baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of(code.name()), "min_count", 1))
                .iconUrl("https://cdn.example.com/" + code.name() + ".png")
                .build();
    }

    private MirrorMonster iconlessMonster() {
        return MirrorMonster.builder()
                .monsterCode(MonsterCode.INNER_SAGE)
                .stageTitles(Map.of("1", "내면 현자"))
                .monsterDescription("설명")
                .category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of("INNER_SAGE"), "min_count", 1))
                .build();
    }

    private UserProfile profileWithFirstMonster(MirrorMonster monster) {
        return UserProfile.builder()
                .userId(testUserId)
                .aiFirstSentence("나는 문제를 해결하는 사람이다.")
                .firstMonsterId(monster.getMonsterId())
                .firstCogniFeatures(List.of("이전 근거"))
                .build();
    }

    private void registerUser(UUID userId) {
        userRepository.save(User.builder()
                .userId(userId)
                .email("user@example.com")
                .passwordHash("hash")
                .role(UserRole.USER)
                .birthDate(LocalDate.of(2000, 1, 1))
                .build());
    }

    @Nested
    @DisplayName("온보딩 제출")
    class SubmitOnboarding {

        @Test
        @DisplayName("정상 제출 시 초기 정확도(12%)와 AI 문장, 배정된 첫 코그니가 반환된다")
        void success() {
            registerUser(testUserId);

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.accuracyPercent()).isEqualTo(BigDecimal.valueOf(12));
            assertThat(response.aiFirstSentence()).isNotBlank();
            assertThat(response.firstCogni()).isNotNull();
            assertThat(response.firstCogni().monsterCode()).isNotBlank();
            assertThat(response.firstCogni().name()).isEqualTo("테스트 칭호");
            assertThat(response.firstCogni().features()).isEmpty();
        }

        @Test
        @DisplayName("가장 많이 드러난 패턴의 몬스터가 첫 코그니로 배정된다")
        void assignsMostDetectedPattern() {
            registerUser(testUserId);
            cogniAi.detections = List.of(
                    new PatternDetection("SELF_BLAME", "근거 1"),
                    new PatternDetection("SELF_BLAME", "근거 2"),
                    new PatternDetection("SELF_BLAME", "근거 3"),
                    new PatternDetection("EXTERNAL_BLAME", "근거 4"));

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.firstCogni().monsterCode()).isEqualTo("SELF_BLAME");
            assertThat(response.firstCogni().features()).containsExactly("근거 1", "근거 2", "근거 3");
        }

        @Test
        @DisplayName("배정된 첫 코그니는 사용자 도감에 1개 등록된다")
        void capturesFirstCogniIntoCollection() {
            registerUser(testUserId);
            cogniAi.detections = List.of(
                    new PatternDetection("PROCRASTINATION", "미룬다"),
                    new PatternDetection("PROCRASTINATION", "또 미룬다"));

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            UUID monsterId = response.firstCogni().monsterId();
            assertThat(userMonsterRepository.findByUserIdAndMonsterId(testUserId, monsterId))
                    .hasValueSatisfying(userMonster -> assertThat(userMonster.getMonsterCount()).isEqualTo(1L));
        }

        @Test
        @DisplayName("아이콘 이미지가 없는 몬스터는 가장 많이 드러나도 첫 코그니로 배정하지 않는다")
        void monsterWithoutIcon_isNotAssigned() {
            registerUser(testUserId);
            mirrorMonsterRepository.save(monster(MonsterCode.ANGER_IGNITER).toBuilder().iconUrl(null).build());
            cogniAi.detections = List.of(
                    new PatternDetection("ANGER_IGNITER", "근거 1"),
                    new PatternDetection("ANGER_IGNITER", "근거 2"));

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.firstCogni().monsterCode()).isNotEqualTo("ANGER_IGNITER");
            assertThat(response.firstCogni().iconUrl()).isNotBlank();
        }

        @Test
        @DisplayName("아이콘 이미지가 있는 몬스터가 하나도 없으면 AI를 부르지 않고 MIRROR_MONSTER_NOT_FOUND로 실패한다")
        void noMonsterWithIcon_failsBeforeAi() {
            registerUser(testUserId);
            mirrorMonsterRepository.findAll().forEach(m -> mirrorMonsterRepository.save(m.toBuilder().iconUrl(" ").build()));

            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, testRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.MIRROR_MONSTER_NOT_FOUND));
            assertThat(cogniAi.calls).isZero();
            assertThat(userProfileRepository.existsByUserId(testUserId)).isFalse();
        }

        @Test
        @DisplayName("AI 분석이 실패해도 첫 코그니가 배정되어 제출이 성공한다")
        void cogniAnalysisFailure_stillAssignsCogni() {
            registerUser(testUserId);
            cogniAi.fail = true;

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.firstCogni()).isNotNull();
        }

        @Test
        @DisplayName("한 문장을 보낸 경우 최소 10자 미만이면 VALIDATION_FAILED이고 저장되지 않는다")
        void shortSentence_throwsValidationFailed() {
            registerUser(testUserId);
            OnboardingRequest shortRequest = new OnboardingRequest(
                    "짧은 문장", "문제 해결 능력", "침착하다", "코딩", null);

            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, shortRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
            assertThat(userProfileRepository.existsByUserId(testUserId)).isFalse();
        }

        @Test
        @DisplayName("한 문장 소개 없이 밸런스 게임 답변만 보내면 제출된다")
        void balanceGamePath_succeeds() {
            registerUser(testUserId);

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, balanceRequest());

            assertThat(response.firstCogni()).isNotNull();
            assertThat(response.aiFirstSentence()).isNotBlank();
        }

        @Test
        @DisplayName("한 문장 소개도 밸런스 게임 답변도 없으면 VALIDATION_FAILED이다")
        void neitherPath_throwsValidationFailed() {
            registerUser(testUserId);
            OnboardingRequest empty = new OnboardingRequest(null, null, null, null, null);

            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, empty))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("한 문장 경로에서 강점, 타인의 평가, 좋아하는 것 중 하나라도 비면 VALIDATION_FAILED이다")
        void sentencePathMissingField_throwsValidationFailed() {
            registerUser(testUserId);
            OnboardingRequest missingFavorite = new OnboardingRequest(
                    "나는 성장하는 사람이다 정말로", "문제 해결 능력", "침착하다", null, null);

            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, missingFavorite))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("존재하지 않는 사용자의 온보딩 제출 시 USER_NOT_FOUND 예외가 발생한다")
        void userNotFound_throwsException() {
            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, testRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.USER_NOT_FOUND));
        }

        @Test
        @DisplayName("이미 온보딩을 완료한 사용자가 다시 제출 시 ONBOARDING_ALREADY_SUBMITTED 예외가 발생한다")
        void alreadySubmitted_throwsException() {
            registerUser(testUserId);
            onboardingService.submitOnboarding(testUserId, testRequest);

            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, testRequest))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.ONBOARDING_ALREADY_SUBMITTED));
        }

        @Test
        @DisplayName("AI 호출이 실패해도 대체 문장으로 온보딩이 저장되어 결과 조회가 가능하다")
        void aiFailure_savesProfileWithFallbackSentence() {
            registerUser(testUserId);
            cogniAi.failSentence = true;
            OnboardingService failingAiService = newService(cogniAi);

            OnboardingResultResponse submitted = failingAiService.submitOnboarding(testUserId, testRequest);

            assertThat(submitted.aiFirstSentence()).startsWith("나는 ").endsWith("사람이다.");
            assertThat(failingAiService.getOnboardingResult(testUserId).aiFirstSentence())
                    .isEqualTo(submitted.aiFirstSentence());
        }
    }

    @Nested
    @DisplayName("온보딩 결과 조회")
    class GetOnboardingResult {

        @Test
        @DisplayName("온보딩 결과 조회 시 프로필의 AI 문장, 최신 정확도, 첫 코그니를 반환한다")
        void success() {
            MirrorMonster assigned = mirrorMonsterRepository.findAll().get(0);
            userProfileRepository.save(UserProfile.builder()
                    .userId(testUserId)
                    .selfStrength("문제 해결 능력")
                    .othersFeedback("침착하다")
                    .favoriteThing("코딩")
                    .aiFirstSentence("나는 문제를 해결하는 사람이다.")
                    .firstMonsterId(assigned.getMonsterId())
                    .build());
            accuracyLogRepository.save(AccuracyLog.builder()
                    .userId(testUserId).accuracyPercent(BigDecimal.valueOf(45))
                    .xpDelta(10.0).maeDelta(5.0)
                    .scoreBasis(com.example.metame_backend.domain.user.domain.ScoreBasis.BOTH).build());

            OnboardingResultResponse response = onboardingService.getOnboardingResult(testUserId);

            assertThat(response.accuracyPercent()).isEqualTo(BigDecimal.valueOf(45));
            assertThat(response.aiFirstSentence()).isEqualTo("나는 문제를 해결하는 사람이다.");
            assertThat(response.firstCogni().monsterId()).isEqualTo(assigned.getMonsterId());
        }

        @Test
        @DisplayName("아이콘 없는 몬스터가 첫 코그니면 같은 분류의 아이콘 있는 몬스터로 다시 배정하고 도감에 넣는다")
        void firstCogniWithoutIcon_reassigned() {
            MirrorMonster iconless = mirrorMonsterRepository.save(MirrorMonster.builder()
                    .monsterCode(MonsterCode.INNER_SAGE)
                    .stageTitles(Map.of("1", "내면 현자"))
                    .monsterDescription("설명")
                    .category(MonsterCategory.COGNITIVE)
                    .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                    .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                    .conditionType(ConditionType.PATTERN_COUNT)
                    .conditionValue(Map.of("tags", List.of("INNER_SAGE"), "min_count", 1))
                    .build());
            userProfileRepository.save(UserProfile.builder()
                    .userId(testUserId)
                    .selfStrength("문제 해결 능력")
                    .othersFeedback("침착하다")
                    .favoriteThing("코딩")
                    .aiFirstSentence("나는 문제를 해결하는 사람이다.")
                    .firstMonsterId(iconless.getMonsterId())
                    .firstCogniFeatures(List.of("이전 근거"))
                    .build());

            OnboardingResultResponse first = onboardingService.getOnboardingResult(testUserId);

            assertThat(first.firstCogni().monsterId()).isNotEqualTo(iconless.getMonsterId());
            assertThat(first.firstCogni().iconUrl()).isNotBlank();
            assertThat(first.firstCogni().features()).isEmpty();
            assertThat(userProfileRepository.findByUserId(testUserId).orElseThrow().getFirstMonsterId())
                    .isEqualTo(first.firstCogni().monsterId());
            assertThat(userMonsterRepository.findByUserIdAndMonsterId(testUserId, first.firstCogni().monsterId())).isPresent();
            // 다시 조회해도 같은 몬스터를 준다.
            assertThat(onboardingService.getOnboardingResult(testUserId).firstCogni().monsterId())
                    .isEqualTo(first.firstCogni().monsterId());
        }

        @Test
        @DisplayName("잠금을 기다리는 동안 다른 요청이 이미 다시 배정했으면 또 바꾸거나 포획하지 않는다")
        void firstCogniWithoutIcon_alreadyReassignedByConcurrentRequest_doesNotCaptureAgain() {
            MirrorMonster iconless = mirrorMonsterRepository.save(iconlessMonster());
            MirrorMonster alreadyAssigned = mirrorMonsterRepository.findAll().stream()
                    .filter(monster -> monster.getIconUrl() != null)
                    .findFirst().orElseThrow();
            // 첫 조회는 아이콘 없는 프로필을 보지만, 잠근 뒤 다시 읽으면 다른 요청이 이미 바꿔 둔 상태다.
            FakeUserProfileRepository racingProfiles = new FakeUserProfileRepository() {
                @Override
                public Optional<UserProfile> findByUserIdForUpdate(UUID userId) {
                    save(super.findByUserId(userId).orElseThrow()
                            .withFirstMonsterId(alreadyAssigned.getMonsterId()).withFirstCogniFeatures(List.of()));
                    return super.findByUserIdForUpdate(userId);
                }
            };
            racingProfiles.save(profileWithFirstMonster(iconless));
            OnboardingService service = new OnboardingService(
                    userRepository, racingProfiles, accuracyLogRepository, cogniAi,
                    mirrorMonsterRepository, userMonsterRepository);

            OnboardingResultResponse response = service.getOnboardingResult(testUserId);

            assertThat(response.firstCogni().monsterId()).isEqualTo(alreadyAssigned.getMonsterId());
            assertThat(userMonsterRepository.findByUserIdAndMonsterId(testUserId, alreadyAssigned.getMonsterId())).isEmpty();
        }

        @Test
        @DisplayName("카탈로그를 읽어 오는 순서가 달라도 같은 계정은 같은 몬스터로 다시 배정된다")
        void firstCogniWithoutIcon_reassignmentIgnoresCatalogOrder() {
            List<MirrorMonster> withIcon = mirrorMonsterRepository.findAll();
            MirrorMonster iconless = mirrorMonsterRepository.save(iconlessMonster());

            FakeMirrorMonsterRepository reversed = new FakeMirrorMonsterRepository();
            reversed.save(iconless);
            for (int i = withIcon.size() - 1; i >= 0; i--) {
                reversed.save(withIcon.get(i));
            }
            FakeUserProfileRepository otherProfiles = new FakeUserProfileRepository();
            otherProfiles.save(profileWithFirstMonster(iconless));
            OnboardingService reversedService = new OnboardingService(
                    userRepository, otherProfiles, accuracyLogRepository, cogniAi,
                    reversed, new FakeUserMonsterRepository(reversed));
            userProfileRepository.save(profileWithFirstMonster(iconless));

            UUID inOrder = onboardingService.getOnboardingResult(testUserId).firstCogni().monsterId();
            UUID inReverse = reversedService.getOnboardingResult(testUserId).firstCogni().monsterId();

            assertThat(inReverse).isEqualTo(inOrder);
        }

        @Test
        @DisplayName("첫 코그니가 없는 프로필(기존 계정)은 first_cogni가 null이다")
        void profileWithoutCogni_returnsNull() {
            userProfileRepository.save(UserProfile.builder()
                    .userId(testUserId)
                    .selfStrength("문제 해결 능력")
                    .othersFeedback("침착하다")
                    .favoriteThing("코딩")
                    .aiFirstSentence("나는 문제를 해결하는 사람이다.")
                    .build());

            OnboardingResultResponse response = onboardingService.getOnboardingResult(testUserId);

            assertThat(response.firstCogni()).isNull();
        }

        @Test
        @DisplayName("온보딩을 완료하지 않은 사용자 조회 시 ONBOARDING_NOT_FOUND 예외가 발생한다")
        void notFound_throwsException() {
            assertThatThrownBy(() -> onboardingService.getOnboardingResult(testUserId))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.ONBOARDING_NOT_FOUND));
        }
    }


    @Nested
    @DisplayName("한 문장 경계값")
    class OneSentenceBoundary {

        private OnboardingResultResponse submitWithSentence(String sentence) {
            registerUser(testUserId);
            return onboardingService.submitOnboarding(testUserId, new OnboardingRequest(
                    sentence, "문제 해결 능력", "침착하다", "코딩", null));
        }

        @Test
        @DisplayName("공백을 뺀 길이가 9자이면 VALIDATION_FAILED이다")
        void nineCharacters_fails() {
            assertThatThrownBy(() -> submitWithSentence("가나다라마바사아아"))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("정확히 10자이면 제출된다")
        void tenCharacters_succeeds() {
            assertThat(submitWithSentence("가나다라마바사아아자").firstCogni()).isNotNull();
        }

        @Test
        @DisplayName("앞뒤 공백을 빼면 9자이면 공백이 많아도 VALIDATION_FAILED이다")
        void paddedNineCharacters_fails() {
            assertThatThrownBy(() -> submitWithSentence("   가나다라마바사아아   "))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
        }

        @Test
        @DisplayName("공백만 있는 한 문장은 입력이 없는 것으로 보고 VALIDATION_FAILED이다")
        void whitespaceOnlySentence_throwsValidationFailed() {
            registerUser(testUserId);
            OnboardingRequest blank = new OnboardingRequest(
                    "          ", "문제 해결 능력", "침착하다", "코딩", null);

            assertThatThrownBy(() -> onboardingService.submitOnboarding(testUserId, blank))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.VALIDATION_FAILED));
        }
    }

    @Nested
    @DisplayName("말투 저장")
    class StyleSaving {

        @Test
        @DisplayName("밸런스 게임 경로는 4번과 5번 답변을 그대로 저장한다")
        void balancePath_savesAnswerStyle() {
            registerUser(testUserId);
            onboardingService.submitOnboarding(testUserId, balanceRequest());

            var saved = userProfileRepository.findByUserId(testUserId).orElseThrow();
            assertThat(saved.getSpeechLevel()).isEqualTo("POLITE_CASUAL");
            assertThat(saved.getFeedbackStyle()).isEqualTo("EVIDENCE_BASED");
        }

        @Test
        @DisplayName("한 문장 소개 경로는 AI가 추측한 말투를 저장한다")
        void sentencePath_savesInferredStyle() {
            registerUser(testUserId);
            cogniAi.style = new OnboardingStyle("PLAIN", "EVIDENCE_BASED");

            onboardingService.submitOnboarding(testUserId, testRequest);

            var saved = userProfileRepository.findByUserId(testUserId).orElseThrow();
            assertThat(saved.getSpeechLevel()).isEqualTo("PLAIN");
            assertThat(saved.getFeedbackStyle()).isEqualTo("EVIDENCE_BASED");
        }

        @Test
        @DisplayName("한 문장 소개 경로에서 AI 추측이 실패해도 제출은 성공하고 기본값을 저장한다")
        void sentencePath_inferenceFailure_savesDefaults() {
            registerUser(testUserId);
            cogniAi.failStyle = true;

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.firstCogni()).isNotNull();
            var saved = userProfileRepository.findByUserId(testUserId).orElseThrow();
            assertThat(saved.getSpeechLevel()).isEqualTo("POLITE_CASUAL");
            assertThat(saved.getFeedbackStyle()).isEqualTo("WARM_EMPATHY");
        }
    }

    @Nested
    @DisplayName("분석 입력과 예외 감지 결과")
    class AnalysisInput {

        @Test
        @DisplayName("한 문장 경로의 분석 텍스트에는 문장과 3개 항목이 들어간다")
        void sentencePath_analysisTextHasAllFields() {
            registerUser(testUserId);

            onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(cogniAi.lastText).isEqualTo(
                    "나는 성장하는 사람이다 정말로\n문제 해결 능력\n침착하다\n코딩");
        }

        @Test
        @DisplayName("밸런스 게임 경로의 분석 텍스트에는 질문과 답변이 질문 순서대로 들어간다")
        void balancePath_analysisTextHasQuestionsAndAnswers() {
            registerUser(testUserId);

            onboardingService.submitOnboarding(testUserId, balanceRequest());

            assertThat(cogniAi.lastText)
                    .contains("내가 뭘 좋아하고 잘하는지, 얼마나 알고 있다고 느끼세요?\n답: 꽤 알아요")
                    .contains("기록을 통해 가장 알고 싶은 나는 어떤 모습인가요?\n답: 감정이 움직이는 패턴")
                    .contains("기록이 쌓이면 무엇을 가장 먼저 보고 싶나요?\n답: 나의 강점");
        }

        @Test
        @DisplayName("카탈로그에 없는 태그만 감지되면 COMMON 중에서 무작위로 배정되고 근거는 비어 있다")
        void unknownTagsOnly_assignsCommonWithoutReasons() {
            registerUser(testUserId);
            cogniAi.detections = List.of(new PatternDetection("SLIME_UNKNOWN", "근거"));

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.firstCogni().features()).isEmpty();
            assertThat(response.firstCogni().monsterCode()).isIn("EXTERNAL_BLAME", "SELF_BLAME", "PROCRASTINATION");
        }

        @Test
        @DisplayName("빈 근거 문구는 features에서 제외된다")
        void blankReasonsAreDropped() {
            registerUser(testUserId);
            cogniAi.detections = List.of(
                    new PatternDetection("SELF_BLAME", ""),
                    new PatternDetection("SELF_BLAME", "근거 A"));

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.firstCogni().monsterCode()).isEqualTo("SELF_BLAME");
            assertThat(response.firstCogni().features()).containsExactly("근거 A");
        }

        @Test
        @DisplayName("AI 분석이 실패하면 근거는 비어 있고 제출은 성공한다")
        void aiFailure_hasEmptyFeatures() {
            registerUser(testUserId);
            cogniAi.fail = true;

            OnboardingResultResponse response = onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(response.firstCogni().features()).isEmpty();
        }

        @Test
        @DisplayName("결과 조회 시 저장된 근거 문구를 그대로 돌려준다")
        void getResult_returnsSavedReasons() {
            registerUser(testUserId);
            cogniAi.detections = List.of(new PatternDetection("SELF_BLAME", "근거 X"));
            onboardingService.submitOnboarding(testUserId, testRequest);

            assertThat(onboardingService.getOnboardingResult(testUserId).firstCogni().features())
                    .containsExactly("근거 X");
        }
    }

    /**
     * 첫 문장은 실제 스텁으로, 패턴 분석은 테스트에서 결과를 지정할 수 있게 대체한다.
     */
    private static class TestCogniAi implements AIGenerationPort {

        private final AIGenerationPort sentenceAi = new StubAIGenerationClient();
        private List<PatternDetection> detections = List.of();
        private boolean fail;
        private boolean failSentence;
        private String lastText;
        private OnboardingStyle style = OnboardingStyle.defaults();
        private boolean failStyle;
        private int calls;

        @Override
        public String generateFirstSentence(FirstSentenceInput input) {
            calls++;
            if (failSentence) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED);
            }
            return sentenceAi.generateFirstSentence(input);
        }

        @Override
        public OnboardingStyle inferStyle(String profileText) {
            calls++;
            if (failStyle) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED);
            }
            return style;
        }

        @Override
        public List<PatternDetection> detectPatterns(String text, Map<String, String> catalog) {
            calls++;
            lastText = text;
            if (fail) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED);
            }
            return detections;
        }
    }
}
