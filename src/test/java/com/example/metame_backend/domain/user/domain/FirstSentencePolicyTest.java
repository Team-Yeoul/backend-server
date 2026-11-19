package com.example.metame_backend.domain.user.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 첫 문장 계약: API 명세 예시와 모든 생성 프롬프트의 규칙("나는 "으로 시작, "사람이다."로 끝, 50자 이내, 한 문장)
 * + 입력에 없는 성격·능력·경험을 단정하지 않을 것.
 */
@DisplayName("첫 문장 계약 (FirstSentencePolicy)")
class FirstSentencePolicyTest {

    // API 명세 요청 예시
    private static final String SPEC_INPUT = String.join("\n",
            "나는 몰입할 때 가장 나다운 사람입니다", "새로운 것을 빨리 이해합니다", "설명을 잘한다는 말을 들어요",
            "프로그래밍과 문제 해결");
    // 실제 Flow 호출(가상 데이터)에 쓴 입력
    private static final String FLOW_INPUT = String.join("\n",
            "처음 해보는 일도 순서를 먼저 정리해 보고 시작하는 편이라고 생각한다.",
            "동아리 친구들이 회의 내용을 깔끔하게 정리해 준다고 말해 준다.",
            "요즘 보드게임 규칙을 익혀서 친구들에게 설명하는 것에 관심이 있다.");
    // 실제 Onboarding Flow(별칭 QFWY1QE7YP, 버전 3) PASS 응답의 first_sentence
    private static final String REAL_FLOW_SENTENCE = "새로운 것을 배울 때 순서를 정리하고 시작하려는 모습을 보이고 있으며, "
            + "현재 보드게임 규칙 설명에 관심을 두고 있는 것으로 보여요. "
            + "주변에서는 회의 내용을 깔끔하게 정리하는 모습을 긍정적으로 평가한 것으로 나타났어요.";

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "나는 문제를 구조화하며 성장하는 사람입니다",       // API 명세 응답 예시
            "나는 문제를 구조화하며 성장하는 사람이다.",        // 프롬프트 규칙 형식
            "나는 새로운 것을 빨리 이해하고 설명하는 사람이다.",
            "\"  “나는 몰입할 때 가장 나다운 사람이다.”  \""  // 따옴표·앞뒤 공백은 정리 후 판정
    })
    @DisplayName("기존 명세 형식이고 입력에 근거한 문장은 통과한다")
    void specConformingSentencesPass(String sentence) {
        assertThat(FirstSentencePolicy.violation(FirstSentencePolicy.normalize(sentence), SPEC_INPUT)).isEmpty();
    }

    @Test
    @DisplayName("실제 Flow 출력 first_sentence는 기존 계약 위반이다 (\"나는\"으로 시작하지 않는 세 문장, 약 120자)")
    void realFlowSentenceViolatesContract() {
        assertThat(REAL_FLOW_SENTENCE.length()).isGreaterThan(FirstSentencePolicy.MAX_LENGTH);
        assertThat(FirstSentencePolicy.violation(REAL_FLOW_SENTENCE, FLOW_INPUT)).contains("NOT_STARTING_WITH_NANEUN");
    }

    @Test
    @DisplayName("실제 Flow 입력으로 계약을 지키는 문장(프롬프트 수정안의 기대 출력)은 통과한다")
    void conformingSentenceForRealFlowInputPasses() {
        assertThat(FirstSentencePolicy.violation("나는 순서를 정리하고 규칙을 설명하기 좋아하는 사람이다.", FLOW_INPUT)).isEmpty();
    }

    @ParameterizedTest(name = "{1} ← {0}")
    @CsvSource(delimiter = '|', value = {
            "''|BLANK",
            "새로운 것을 빨리 이해하는 사람이다.|NOT_STARTING_WITH_NANEUN",
            "나는 새로운 것을 빨리 이해한다.|NOT_ENDING_WITH_SARAM",
            "나는 새로운 것을 빨리 이해하는 사람인 것 같아요.|NOT_ENDING_WITH_SARAM",
            "나는 새로운 것을 빨리 이해하고, 설명을 잘하며, 프로그래밍과 문제 해결을 즐기고, 몰입할 때 가장 나다운 사람이다.|TOO_LONG",
            "나는 빨리 이해한다. 그리고 설명하는 사람이다.|MULTIPLE_SENTENCES",
            "나는 ADHD 성향으로 몰입하는 사람이다.|LABEL_OR_DIAGNOSIS",
            "나는 INTJ처럼 문제를 푸는 사람이다.|LABEL_OR_DIAGNOSIS",
            "나는 항상 완벽하게 설명하는 사람이다.|ABSOLUTE_CLAIM_NOT_IN_INPUT",
            "나는 타고난 프로그래밍 천재인 사람이다.|ABSOLUTE_CLAIM_NOT_IN_INPUT",
            "나는 10년 넘게 프로그래밍한 사람이다.|NUMBER_NOT_IN_INPUT",
            "나는 요리와 여행에 열정적인 사람이다.|NOT_GROUNDED_IN_INPUT"
    })
    @DisplayName("형식 위반과 입력에 없는 성격·능력·경험 단정은 막는다")
    void violationsAreDetected(String sentence, String reason) {
        assertThat(FirstSentencePolicy.violation(FirstSentencePolicy.normalize(sentence), SPEC_INPUT)).contains(reason);
    }

    @Test
    @DisplayName("절대 표현은 사용자가 직접 쓴 말이면 허용하고, 진단명은 입력에 있어도 막는다")
    void absolutesAllowedOnlyWhenUserWroteThem() {
        String input = "항상 계획을 먼저 세운다\n우울증 진단을 받은 적이 있다";

        assertThat(FirstSentencePolicy.violation("나는 항상 계획을 먼저 세우는 사람이다.", input)).isEmpty();
        assertThat(FirstSentencePolicy.violation("나는 우울증을 견디며 계획하는 사람이다.", input))
                .contains("LABEL_OR_DIAGNOSIS");
    }

    @Test
    @DisplayName("감정 단어나 일반 단어(우울할 때, 장애물)는 진단명으로 보지 않는다")
    void emotionWordsAreNotDiagnoses() {
        String input = "우울할 때도 장애물을 하나씩 넘는다";

        assertThat(FirstSentencePolicy.violation("나는 우울할 때도 장애물을 넘는 사람이다.", input)).isEmpty();
    }

    @Test
    @DisplayName("50자 경계: 50자는 통과, 51자는 TOO_LONG")
    void lengthBoundary() {
        String input = "가나다라마바사아자차카타파하";
        String core = "가나다라마바사아자차카타파하".repeat(4);
        String fifty = "나는 " + core.substring(0, 50 - "나는 ".length() - "사람이다.".length()) + "사람이다.";
        String fiftyOne = "나는 " + core.substring(0, 51 - "나는 ".length() - "사람이다.".length()) + "사람이다.";

        assertThat(fifty).hasSize(50);
        assertThat(FirstSentencePolicy.violation(fifty, input)).isEmpty();
        assertThat(FirstSentencePolicy.violation(fiftyOne, input)).contains("TOO_LONG");
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "끈기|나는 '끈기'를 강점으로 꼽은 사람이다.",                                  // 받침 없음 → 를
            "문제 해결 능력|나는 '문제 해결 능력'을 강점으로 꼽은 사람이다.",              // 받침 있음 → 을
            "\"  새로운 것을 빨리 이해합니다.  \"|나는 '새로운 것을 빨리 이해합니다'를 강점으로 꼽은 사람이다.", // 끝 마침표·공백 정리
            "3년째 매일 달리기|나는 '3년째 매일 달리기'를 강점으로 꼽은 사람이다.",          // 입력에 있는 숫자는 허용
            "#집중력!!|나는 '#집중력'을 강점으로 꼽은 사람이다.",                           // 특수문자는 그대로, 끝 느낌표만 정리
            "Java|나는 'Java'을(를) 강점으로 꼽은 사람이다.",                                 // 한글이 아니면 을(를)
            "자격증 취득|나는 '자격증 취득'을 강점으로 꼽은 사람이다."                         // …증으로 끝나는 일반 명사
    })
    @DisplayName("대체 문장은 사용자가 쓴 강점을 고치지 않고 인용하며, 같은 계약을 통과한다")
    void fallbackQuotesStrengthAndPassesContract(String strength, String expected) {
        String input = "나는 나를 알고 싶은 사람이다\n" + strength + "\n친구들이 차분하다고 한다\n그림";

        String fallback = FirstSentencePolicy.fallback(strength, input);

        assertThat(fallback).isEqualTo(expected);
        assertThat(FirstSentencePolicy.violation(fallback, input)).isEmpty();
    }

    @ParameterizedTest(name = "[{0}]")
    @NullSource
    @ValueSource(strings = {
            "",
            "     ",
            "처음 해보는 일도 순서를 먼저 정리해 보고 시작하는 편이다",   // 인용하면 50자 초과 → 자르지 않음
            "빨리 이해한다. 설명도 잘한다",                             // 여러 문장
            "ADHD 덕분의 몰입"                                          // 진단명은 입력에 있어도 쓰지 않음
    })
    @DisplayName("강점이 없거나 인용하면 계약을 어기는 경우 강점을 자르거나 고치지 않고 고정 대체 문장을 쓴다")
    void fallbackUsesDefaultWhenStrengthCannotBeQuoted(String strength) {
        String input = "나는 나를 알고 싶은 사람이다\n" + strength + "\n친구들이 차분하다고 한다\n그림";

        assertThat(FirstSentencePolicy.fallback(strength, input)).isEqualTo(FirstSentencePolicy.DEFAULT_SENTENCE);
    }

    @Test
    @DisplayName("고정 대체 문장은 형식 계약을 지키고 진단명·절대 표현·숫자가 없다 (사용자에 대한 주장이 없어 근거 검사는 해당 없음)")
    void defaultSentenceSatisfiesFormat() {
        assertThat(FirstSentencePolicy.violation(FirstSentencePolicy.DEFAULT_SENTENCE, FirstSentencePolicy.DEFAULT_SENTENCE))
                .isEmpty();
    }

    // ---- CodeRabbit 리뷰(PR #107) 재현 ----

    @Test
    @DisplayName("[리뷰] 마침표 없는 \"사람이다\"는 계약 위반이고, normalize가 마침표를 채워 정상 문장은 살린다")
    void sarmidaWithoutPeriod() {
        assertThat(FirstSentencePolicy.violation("나는 끈기 있는 사람이다", "끈기")).contains("NOT_ENDING_WITH_SARAM");
        assertThat(FirstSentencePolicy.normalize("나는 끈기 있는 사람이다")).isEqualTo("나는 끈기 있는 사람이다.");
        assertThat(FirstSentencePolicy.normalize("나는 문제를 구조화하며 성장하는 사람입니다"))
                .isEqualTo("나는 문제를 구조화하며 성장하는 사람입니다");  // 명세 예시(마침표 없는 사람입니다)는 그대로
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "나는 조현병을 겪으며 계획하는 사람이다.",
            "나는 불면증 속에서도 계획하는 사람이다.",
            "나는 섭식장애를 이겨내며 계획하는 사람이다.",
            "나는 양극성 장애와 함께 계획하는 사람이다."
    })
    @DisplayName("[리뷰] 진단명(목록의 …병·…증, …장애 꼴)이 입력에 없으면 막는다")
    void unlistedDiagnosisNotInInput(String sentence) {
        assertThat(FirstSentencePolicy.violation(sentence, "주말마다 계획을 세운다")).contains("LABEL_OR_DIAGNOSIS");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "나는 배움에 대한 갈증을 가진 사람이다.|새로운 걸 배울 때 갈증을 느낀다",      // 입력에 있는 일반 단어
            "나는 궁금증을 꼼꼼하게 검증하는 사람이다.|궁금증이 생기면 꼼꼼하게 확인한다",  // 검증하는(…증+하다)은 진단명이 아님
            "나는 우울할 때도 장애물을 넘는 사람이다.|우울할 때도 장애물을 하나씩 넘는다"
    })
    @DisplayName("[리뷰] …증·…병으로 끝나도 입력에 있는 일반 단어나 '…증하다' 동사는 막지 않는다")
    void everydayWordsAreNotDiagnoses(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).isEmpty();
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 1년 동안 계획을 지킨 사람이다.|10년 동안 계획을 세웠다",                     // 10 → 1 (부분 문자열)
            "나는 5시간씩 계획을 세우는 사람이다.|5시에 일어나 3시간씩 계획을 세운다",          // 3시간 → 5시간 (5는 다른 곳에 있음)
            "나는 3번 넘게 계획을 고치는 사람이다.|계획을 2번 고치고 3명에게 보여 준다"        // 2번 → 3번 (3은 다른 곳에 있음)
    })
    @DisplayName("[리뷰] 입력의 숫자·단위를 다른 값으로 바꾸면 막는다")
    void changedNumbersAreRejected(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).contains("NUMBER_NOT_IN_INPUT");
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 3시간씩 계획을 세우는 사람이다.|매일 3시간 동안 계획을 세운다",       // 조사·어미만 다름
            "나는 2번이나 계획을 고친 사람이다.|계획을 2번 고쳤다",
            "나는 10년 동안 계획을 지킨 사람이다.|10년 동안 계획을 세웠다"
    })
    @DisplayName("[리뷰] 같은 숫자·단위를 조사만 바꿔 옮긴 정상 문장은 통과한다")
    void sameNumbersWithDifferentParticlesPass(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).isEmpty();
    }

    // ---- CodeRabbit 리뷰(PR #113) 재현 ----

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 5년 동안 계획을 세운 사람이다.|1.5년 동안 계획을 세웠다",          // 1.5년 → 5년 (소수 부분만 떼어 냄)
            "나는 5시간씩 계획을 세우는 사람이다.|매일 1.5시간씩 계획을 세운다",     // 1.5시간 → 5시간
            "나는 1시간씩 계획을 세우는 사람이다.|매일 1.5시간씩 계획을 세운다",     // 1.5시간 → 1시간
            "나는 1.5년 동안 계획을 세운 사람이다.|5년 동안 계획을 세웠다"           // 5년 → 1.5년
    })
    @DisplayName("[리뷰] 소수는 전체 값으로 비교해서, 입력의 소수를 다른 값으로 바꾸면 막는다")
    void changedDecimalNumbersAreRejected(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).contains("NUMBER_NOT_IN_INPUT");
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 1.5시간씩 계획을 세우는 사람이다.|매일 1.5시간씩 계획을 세운다",
            "나는 1.5년 동안 계획을 지킨 사람이다.|1.5년 동안 계획을 세웠다",
            "나는 남보다 2.5배 더 계획하는 사람이다.|남보다 2.5배 더 계획한다"
    })
    @DisplayName("[리뷰] 입력의 소수를 그대로 옮긴 정상 문장은 통과한다 (숫자 사이 마침표는 문장 끝이 아니다)")
    void sameDecimalNumbersPass(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).isEmpty();
    }

    @Test
    @DisplayName("[리뷰] 숫자 뒤 마침표라도 다음 글자가 숫자가 아니면 문장 구분으로 본다")
    void periodAfterNumberStillBreaksSentence() {
        assertThat(FirstSentencePolicy.violation("나는 3시간 일했다. 5시간 쉬는 사람이다.", "3시간 일하고 5시간 쉰다"))
                .contains("MULTIPLE_SENTENCES");
        assertThat(FirstSentencePolicy.violation("나는 3. 5시간 쉬는 사람이다.", "3시간 일하고 5시간 쉰다"))
                .contains("MULTIPLE_SENTENCES");
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 조현병을 겪으며 계획하는 사람이다.|조현병을 겪으며 계획한다",
            "나는 불면증 속에서도 계획하는 사람이다.|불면증이 있어도 매일 계획한다",
            "나는 섭식장애를 이겨내며 계획하는 사람이다.|섭식장애를 이겨내며 계획한다",
            "나는 양극성 장애와 함께 계획하는 사람이다.|양극성 장애와 함께 계획한다"
    })
    @DisplayName("[리뷰] 목록에 없는 진단명도 입력에 있다는 이유로 허용하지 않는다")
    void inputSuppliedDiagnosisIsRejected(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).contains("LABEL_OR_DIAGNOSIS");
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 싫증 내지 않고 계획하는 사람이다.|싫증 내지 않고 계획한다",
            "나는 검증을 중시하며 계획하는 사람이다.|검증을 중시한다"
    })
    @DisplayName("[리뷰] …증으로 끝나는 일반 단어(싫증, 검증)는 진단명으로 보지 않는다")
    void ordinaryJeungWordsPass(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).isEmpty();
    }

    // ---- CodeRabbit 리뷰(PR #113, 0077d22) 재현 ----

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 자격증 취득을 준비하는 사람이다.|자격증 취득",
            "나는 영수증 정리를 잘하는 사람이다.|영수증 정리를 잘한다",
            "나는 꽃병을 만드는 사람이다.|꽃병을 만든다",
            "나는 물병을 챙기는 사람이다.|물병을 챙긴다",
            "나는 인증 절차를 꼼꼼히 챙기는 사람이다.|인증 절차를 꼼꼼히 챙긴다",
            "나는 검증을 중시하며 계획하는 사람이다.|검증을 중시한다",
            "나는 배움에 대한 갈증을 가진 사람이다.|새로운 걸 배울 때 갈증을 느낀다"
    })
    @DisplayName("[리뷰] …증·…병으로 끝나는 일반 명사(자격증, 영수증, 꽃병, 물병 등)는 진단명으로 보지 않는다")
    void ordinaryNounsEndingLikeDiagnosesPass(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            // 기존 목록
            "우울증", "불안장애", "공황장애", "ADHD", "자폐", "강박증", "성격장애", "발달장애", "조울증",
            "번아웃 증후군", "만성 질환",
            // 기존에 접미어 꼴로 막던 진단명 (명시 목록과 …장애 꼴로 유지)
            "조현병", "불면증", "섭식장애", "양극성 장애", "거식증", "폭식증", "사회공포증", "치매"
    })
    @DisplayName("[리뷰] 진단명은 입력에 있어도 첫 문장에 쓰면 막는다")
    void diagnosesAreRejectedEvenWhenInInput(String diagnosis) {
        String input = diagnosis + "과 함께 매일 계획한다";

        assertThat(FirstSentencePolicy.violation("나는 " + diagnosis + "과 함께 계획하는 사람이다.", input))
                .contains("LABEL_OR_DIAGNOSIS");
    }

    @Test
    @DisplayName("[한계] '…장애' 꼴은 진단명이 아닌 '서버 장애'도 막는다 (대체 문장으로 저장됨)")
    void outageIsRejectedAsKnownLimitation() {
        assertThat(FirstSentencePolicy.violation("나는 서버 장애를 빠르게 해결하는 사람이다.", "서버 장애를 빠르게 해결한다"))
                .contains("LABEL_OR_DIAGNOSIS");
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 결벽증이 있는 사람이다.|결벽증이 있어서 매일 정리한다",
            "나는 건강염려증을 겪으며 계획하는 사람이다.|건강염려증을 겪으며 계획한다",
            "나는 알코올 의존증을 이겨내는 사람이다.|알코올 의존증을 이겨내고 있다",
            "나는 정신병을 앓으며 버티는 사람이다.|정신병을 앓으며 버틴다",
            "나는 화병을 앓으며 버티는 사람이다.|화병을 앓으며 버틴다",
            "나는 화병에 시달리며 계획하는 사람이다.|화병에 시달리며 계획한다",
            "나는 화병을 다스리며 계획하는 사람이다.|화병을 다스리며 계획한다"
    })
    @DisplayName("[리뷰] 진단성 자기 규정(결벽증, 건강염려증, 의존증, 정신병, 화병)은 입력에 있어도 막는다")
    void diagnosticSelfLabelsAreRejected(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).contains("LABEL_OR_DIAGNOSIS");
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 화병에 꽃을 꽂는 사람이다.|화병에 꽃을 꽂는다",          // 화병(花甁) = 꽃병
            "나는 화병을 만드는 사람이다.|도자기 화병을 만든다",
            "나는 틱톡 영상을 만드는 사람이다.|틱톡 영상을 만든다"          // 짧은 말(틱)은 부분 문자열로 막지 않는다
    })
    @DisplayName("[리뷰] 일반 의미가 있는 짧은 말(꽃병 뜻의 화병, 틱)은 부분 문자열만으로 막지 않는다")
    void shortWordsWithOrdinaryMeaningPass(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).isEmpty();
    }

    // ---- CodeRabbit 리뷰(PR #113, 667547e) 재현 ----

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 화병을 진단받은 사람이다.|화병을 진단받았다",
            "나는 화병 진단을 받은 사람이다.|화병 진단을 받았다",
            "나는 화병으로 진단받은 사람이다.|화병으로 진단받았다",
            "나는 화병을 진단받고 계획하는 사람이다.|화병을 진단받고 매일 계획한다",
            "나는 화병을 앓는 사람이다.|화병을 앓는다",
            "나는 화병을 겪는 사람이다.|화병을 겪는다",
            "나는 화병에 시달리는 사람이다.|화병에 시달린다"
    })
    @DisplayName("[리뷰] 화병을 진단받았다는 표현도 입력에 있어도 막는다")
    void hwabyeongDiagnosisPhrasingIsRejected(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).contains("LABEL_OR_DIAGNOSIS");
    }

    @ParameterizedTest(name = "{1} → {0}")
    @CsvSource(delimiter = '|', value = {
            "나는 화병을 만드는 사람이다.|도자기 화병을 만든다",
            "나는 화병에 꽃을 꽂는 사람이다.|화병에 꽃을 꽂는다",
            "나는 화병을 정리하는 사람이다.|화병을 정리한다",
            // '진단'이 화병과 이어지지 않은 곳에 있으면 막지 않는다
            "나는 화병을 만들고 고장을 진단하는 사람이다.|화병을 만들고 고장을 진단한다",
            "나는 문제를 진단받기 전에 정리하는 사람이다.|문제를 진단받기 전에 정리한다"
    })
    @DisplayName("[리뷰] 꽃병 뜻의 화병과 화병과 무관한 '진단'은 막지 않는다")
    void vaseAndUnrelatedDiagnosisWordPass(String sentence, String input) {
        assertThat(FirstSentencePolicy.violation(sentence, input)).isEmpty();
    }
}
