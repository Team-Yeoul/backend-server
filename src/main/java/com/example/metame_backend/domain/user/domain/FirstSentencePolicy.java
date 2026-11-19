package com.example.metame_backend.domain.user.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * '나의 첫 문장'(ai_first_sentence) 계약.
 * <p>
 * 기존 명세: API 명세의 예시("나는 문제를 구조화하며 성장하는 사람입니다")와 모든 생성 프롬프트(OpenAI·Claude·Bedrock)의 규칙
 * — "나는 "으로 시작, "사람이다."로 끝, 50자 이내, 한 문장. 이 계약을 완화하지 않고 AI 출력에 그대로 적용한다.
 * <p>
 * 사실성: 첫 문장은 사용자 입력에서 나와야 하므로 다음을 막는다.
 * <ul>
 *   <li>입력과 겹치는 내용어가 하나도 없는 문장 (입력에 없는 성격·능력을 지어낸 것으로 본다)</li>
 *   <li>입력에 없는 숫자 (경력 연수·순위 같은 경험·능력 주장)</li>
 *   <li>진단명·성격 유형 라벨 (입력에 있어도 단정하지 않는다)</li>
 *   <li>입력에 없는 절대·과장 표현 (항상, 타고난, 천재 등)</li>
 * </ul>
 * 위반 사유는 고정된 코드만 돌려준다(로그에 사용자 입력이나 모델 출력을 남기지 않기 위해).
 * <p>
 * AI 문장을 쓸 수 없을 때의 대체 문장({@link #fallback})도 이 클래스가 만들고, 같은 계약으로 검사한다.
 */
public final class FirstSentencePolicy {

    public static final int MAX_LENGTH = 50;
    /** 사용자에 대한 주장 없이 형식만 지키는 고정 대체 문장. 강점 입력이 없거나 강점 문장이 계약을 어길 때 쓴다. */
    public static final String DEFAULT_SENTENCE = "나는 나를 알아가고 있는 사람이다.";

    // "사람이다."는 마침표까지, "사람입니다"는 마침표가 있어도 없어도 된다(API 명세 예시에 마침표가 없음)
    private static final Pattern ENDING = Pattern.compile("사람(?:이다\\.|입니다\\.?)$");
    // 숫자 사이 마침표(1.5)는 소수점이라 문장 구분으로 보지 않는다
    private static final Pattern SENTENCE_BREAK = Pattern.compile("(?<!\\d)\\.|\\.(?!\\d)|[!?。！？]");
    private static final Pattern TRAILING_SENTENCE_BREAK = Pattern.compile("[.!?。！？]+$");
    // 숫자 전체(소수 포함: 1.5)와 바로 뒤 단위(긴 단위 먼저: 시간 > 시, 번째 > 번). 뒤에 붙는 조사(씩, 이나, 동안)는 비교하지 않는다
    private static final Pattern NUMBER_WITH_UNIT = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s?(번째|시간|개월|군데|가지|차례|퍼센트|번|명|개|시|분|초|살|권|잔|끼|주|달|회|장|곳|년|일|월|등|위|점|배|%)?");
    private static final Pattern MBTI = Pattern.compile("(?i)(?<![A-Z])[EI][NS][TF][JP](?![A-Z])");
    // 진단·유형 명칭 목록. 감정 단어("우울할 때")나 일반 명사(자격증, 꽃병)는 막지 않도록 명칭으로만 한정한다.
    // '…증·…병'은 일반 명사가 많아(자격증, 영수증, 물병) 꼴로 잡지 않고 명칭을 직접 적는다. 모든 진단명을 담지는 않는다
    private static final List<String> DIAGNOSES = List.of(
            "우울증", "불안장애", "공황장애", "adhd", "자폐", "강박증", "성격장애", "발달장애", "질환", "증후군",
            "조울", "사이코패스", "소시오패스", "나르시시스트", "경계성",
            "조현병", "불면증", "거식증", "폭식증", "공포증", "치매", "결벽증", "건강염려증", "의존증", "정신병");
    // '화병'은 꽃병(花甁)이라는 뜻도 있어 부분 문자열로 막지 않고, 앓거나 겪거나 진단받는 말이 바로 이어질 때만
    // 진단 표현으로 본다(화병을 진단받은, 화병 진단을 받은, 화병으로 진단받은)
    private static final Pattern HWABYEONG = Pattern.compile("화병(?:을|이|에|으로)?\\s?(?:앓|겪|시달|다스리|걸리|걸린|걸렸|진단)");
    // 목록에 없는 진단명도 …증후군·…질환·…장애 꼴로 잡는다(장애물은 뺀다). 진단명은 입력에 있어도 막는다
    private static final Pattern DIAGNOSIS_LIKE = Pattern.compile("[가-힣]*(?:증후군|질환|장애(?!물))");
    private static final List<String> ABSOLUTES = List.of(
            "항상", "언제나", "절대", "반드시", "무조건", "타고난", "천재", "완벽", "최고", "누구보다", "전문가");
    // 내용 비교에서 빼는 두 글자 조각: 문장 틀("나는", "사람")과 흔한 어미·조사 조합
    private static final Set<String> STOP_BIGRAMS = Set.of(
            "나는", "사람", "람이", "람입", "이다", "입니", "니다", "하는", "있는", "하고", "하며", "하게", "되는",
            "에서", "으로", "에게", "것을", "것이", "것에", "들을", "들이", "함께");

    private FirstSentencePolicy() {
    }

    /** 앞뒤 공백·감싼 따옴표를 벗기고 연속 공백을 하나로 줄인다. "사람이다"로 끝나면 빠진 마침표를 채운다. */
    public static String normalize(String sentence) {
        if (sentence == null) {
            return "";
        }
        String text = sentence.strip();
        while (text.length() >= 2 && isQuote(text.charAt(0)) && isQuote(text.charAt(text.length() - 1))) {
            text = text.substring(1, text.length() - 1).strip();
        }
        text = text.replaceAll("\\s+", " ");
        return text.endsWith("사람이다") ? text + "." : text;
    }

    /**
     * @param sentence  {@link #normalize}를 거친 첫 문장 (줄바꿈은 normalize에서 공백이 된다)
     * @param userInput 사용자가 쓴 온보딩 입력 전체(한 문장 소개·강점·남이 보는 나·좋아하는 것, 또는 밸런스 게임 답변)
     * @return 위반 사유 코드. 계약을 지키면 empty
     */
    public static Optional<String> violation(String sentence, String userInput) {
        if (sentence == null || sentence.isBlank()) {
            return Optional.of("BLANK");
        }
        if (!sentence.startsWith("나는 ")) {
            return Optional.of("NOT_STARTING_WITH_NANEUN");
        }
        Matcher ending = ENDING.matcher(sentence);
        if (!ending.find()) {
            return Optional.of("NOT_ENDING_WITH_SARAM");
        }
        if (sentence.codePointCount(0, sentence.length()) > MAX_LENGTH) {
            return Optional.of("TOO_LONG");
        }
        String body = sentence.substring(0, ending.start());
        if (SENTENCE_BREAK.matcher(body).find()) {
            return Optional.of("MULTIPLE_SENTENCES");
        }
        String input = userInput == null ? "" : userInput;
        String lowerSentence = sentence.toLowerCase(Locale.ROOT);
        if (MBTI.matcher(sentence).find() || DIAGNOSES.stream().anyMatch(lowerSentence::contains)
                || DIAGNOSIS_LIKE.matcher(body).find() || HWABYEONG.matcher(body).find()) {
            return Optional.of("LABEL_OR_DIAGNOSIS");
        }
        if (ABSOLUTES.stream().anyMatch(word -> sentence.contains(word) && !input.contains(word))) {
            return Optional.of("ABSOLUTE_CLAIM_NOT_IN_INPUT");
        }
        // 숫자는 전체 값과 단위가 입력과 같아야 한다(10 → 1, 3시간 → 5시간, 2번 → 2번째는 위반). 단위 없이 쓴 숫자는 값만 본다
        Set<String> inputNumbers = new HashSet<>();
        Matcher inputNumber = NUMBER_WITH_UNIT.matcher(input);
        while (inputNumber.find()) {
            inputNumbers.add(inputNumber.group(1));
            inputNumbers.add(numberKey(inputNumber));
        }
        Matcher number = NUMBER_WITH_UNIT.matcher(sentence);
        while (number.find()) {
            if (!inputNumbers.contains(numberKey(number))) {
                return Optional.of("NUMBER_NOT_IN_INPUT");
            }
        }
        Set<String> inputBigrams = bigrams(input);
        boolean grounded = bigrams(body.substring("나는 ".length())).stream().anyMatch(inputBigrams::contains);
        if (!grounded) {
            return Optional.of("NOT_GROUNDED_IN_INPUT");
        }
        return Optional.empty();
    }

    /**
     * AI 문장을 쓸 수 없을 때의 대체 문장. 사용자가 쓴 강점을 고치지 않고 인용해, 그것을 강점으로 꼽았다는 사실만 말한다.
     * 이 문장도 같은 계약으로 검사해서 어기면(50자 초과, 여러 문장, 진단명 등) 자르지 않고 {@link #DEFAULT_SENTENCE}를 쓴다.
     */
    public static String fallback(String selfStrength, String userInput) {
        String strength = TRAILING_SENTENCE_BREAK.matcher(normalize(selfStrength)).replaceAll("").strip();
        if (strength.isEmpty()) {
            return DEFAULT_SENTENCE;
        }
        String sentence = "나는 '%s'%s 강점으로 꼽은 사람이다.".formatted(strength, objectParticle(strength));
        return violation(sentence, userInput).isEmpty() ? sentence : DEFAULT_SENTENCE;
    }

    // 마지막 글자가 한글이면 받침 유무로 을/를을 고르고, 영문·숫자 등이면 을(를)로 쓴다
    private static String objectParticle(String word) {
        char last = word.charAt(word.length() - 1);
        if (last < '가' || last > '힣') {
            return "을(를)";
        }
        return (last - '가') % 28 == 0 ? "를" : "을";
    }

    private static String numberKey(Matcher number) {
        return number.group(2) == null ? number.group(1) : number.group(1) + ":" + number.group(2);
    }

    // 공백·문장부호를 뺀 글자(한글·영문·숫자)의 연속 두 글자 조각
    private static Set<String> bigrams(String text) {
        Set<String> result = new HashSet<>();
        for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            for (int i = 0; i + 2 <= word.length(); i++) {
                String bigram = word.substring(i, i + 2);
                if (!STOP_BIGRAMS.contains(bigram)) {
                    result.add(bigram);
                }
            }
        }
        return result;
    }

    private static boolean isQuote(char c) {
        return c == '"' || c == '\'' || c == '“' || c == '”' || c == '‘' || c == '’' || c == '「' || c == '」';
    }
}
