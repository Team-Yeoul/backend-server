package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI가 만든 객관화 문장에서 백엔드가 기계적으로 확인할 수 있는 위험만 검사한다.
 * <p>
 * 원문에 없는 숫자·수량 표현·시간 표현(어제, 오후, 주말 등 고정 목록)·영문 고유명사·인용문, 그리고 객관화 명세(v1.0)의
 * 금지 규칙(1인칭 잔존, 진단명, 판단 표현, 600자 초과)을 잡는다. 한글 고유명사, 새로 덧붙인 사건·원인·장소·인물,
 * 부정·강도 바꾸기 같은 자연어 사실 왜곡은 잡지 못하므로, 이 검사를 통과했다고 사실이 보존됐다고 볼 수는 없다.
 */
final class ObjectiveFactGuard {

    static final int MAX_LENGTH = 600;

    // 객관화 명세 v1.0 validate_objective_mirror 규칙과 같은 목록
    private static final Pattern FIRST_PERSON = Pattern.compile("(^|[\\s,])(?:나|나는|내가|내|저는|제가)(?:[\\s,]|$)");
    private static final List<String> DIAGNOSIS = List.of("우울증", "불안장애", "ADHD", "번아웃입니다");
    private static final List<String> JUDGMENTAL = List.of(
            "과한 반응", "성숙하지 못", "게으른 사람", "잘못 생각", "당연히", "무능한 사람", "문제 있는 사람");

    // 원문에 없는 시점을 덧붙이면 사건이 바뀐다. 공백을 뺀 형태로 비교한다(지난 주 = 지난주)
    private static final List<String> TIME_EXPRESSIONS = List.of(
            "그저께", "그제", "어제", "오늘", "내일", "모레", "새벽", "아침", "오전", "점심", "오후", "저녁", "밤",
            "주말", "평일", "지난주", "이번주", "다음주", "작년", "올해", "내년",
            "월요일", "화요일", "수요일", "목요일", "금요일", "토요일", "일요일");
    // 시간 표현과 글자가 겹치지만 시점이 아닌 말. 비교 전에 원문·생성 문장 모두에서 지운다
    // ('그제야/그제서야' = 그때서야). 조사가 붙은 날짜(그제도, 그제는)는 지우지 않는다
    private static final Pattern NOT_TIME = Pattern.compile("그제서?야");
    // 같은 날을 뜻하는 표현은 비교 전에 한 형태로 맞춘다 (그저께 = 그제)
    private static final Pattern DAY_BEFORE_YESTERDAY = Pattern.compile("그저께");

    private static final Pattern DIGITS = Pattern.compile("\\d+(?:[.,]\\d+)*");
    private static final Pattern LATIN_TOKEN = Pattern.compile("[A-Za-z][A-Za-z0-9]+");
    private static final Pattern QUOTED = Pattern.compile("[\"“”'‘’「『]([^\"“”'‘’」』]{2,})[\"“”'‘’」』]");
    // 고유어 수사 + 단위. '한 일(=했던 일)'처럼 흔한 오탐을 피하려고 일·년은 단위에서 뺀다
    private static final String COUNTERS = "번째|번|명|개월|개|시간|시|분|살|차례|권|잔|끼|주|달|회|장|곳|군데|가지";
    // 수량 표현: 아라비아 숫자 또는 고유어 수사 + 단위. 값과 단위가 모두 원문과 같아야 근거로 인정한다
    private static final Pattern QUANTITY = Pattern.compile(
            "(\\d+|한|첫|두|세|네|다섯|여섯|일곱|여덟|아홉|열)\\s?(" + COUNTERS + ")");
    private static final Map<String, Integer> NATIVE_VALUES = Map.ofEntries(
            Map.entry("한", 1), Map.entry("첫", 1), Map.entry("두", 2), Map.entry("세", 3), Map.entry("네", 4),
            Map.entry("다섯", 5), Map.entry("여섯", 6), Map.entry("일곱", 7), Map.entry("여덟", 8),
            Map.entry("아홉", 9), Map.entry("열", 10));

    private ObjectiveFactGuard() {
    }

    /** 위반이 있으면 고정된 사유 코드를 돌려준다. 사유에는 원문이나 생성 문장을 넣지 않는다(로그용). */
    static Optional<String> violation(String original, String fact) {
        if (fact == null || fact.isBlank()) {
            return Optional.of("blank");
        }
        String source = original == null ? "" : original;
        if (fact.length() > MAX_LENGTH) {
            return Optional.of("too_long");
        }
        if (FIRST_PERSON.matcher(fact).find()) {
            return Optional.of("first_person");
        }
        if (containsNewTerm(fact, source, DIAGNOSIS)) {
            return Optional.of("diagnosis");
        }
        if (containsNewTerm(fact, source, JUDGMENTAL)) {
            return Optional.of("judgmental");
        }
        String compactSource = compact(source);
        if (containsNewTerm(timeText(compact(fact)), timeText(compactSource), TIME_EXPRESSIONS)) {
            return Optional.of("unknown_time");
        }
        Matcher quoted = QUOTED.matcher(fact);
        while (quoted.find()) {
            if (!compactSource.contains(compact(quoted.group(1)))) {
                return Optional.of("unknown_quote");
            }
        }
        String lowerSource = source.toLowerCase(Locale.ROOT);
        Matcher latin = LATIN_TOKEN.matcher(fact);
        while (latin.find()) {
            if (!lowerSource.contains(latin.group().toLowerCase(Locale.ROOT))) {
                return Optional.of("unknown_latin_token");
            }
        }
        Set<String> sourceQuantities = quantities(source);
        Matcher quantity = QUANTITY.matcher(fact);
        StringBuilder rest = new StringBuilder();
        int last = 0;
        while (quantity.find()) {
            if (!sourceQuantities.contains(quantityKey(quantity))) {
                return Optional.of("unknown_number");
            }
            rest.append(fact, last, quantity.start()).append(' ');
            last = quantity.end();
        }
        rest.append(fact.substring(last));
        // 단위 없이 쓰인 숫자는 값만 비교한다 (원문 숫자 또는 같은 값의 수량 표현)
        Matcher digits = DIGITS.matcher(rest);
        while (digits.find()) {
            String number = digits.group().replace(",", "");
            if (!digitValues(source).contains(number)
                    && sourceQuantities.stream().noneMatch(key -> key.startsWith(number + ":"))) {
                return Optional.of("unknown_number");
            }
        }
        return Optional.empty();
    }

    private static boolean containsNewTerm(String fact, String source, List<String> terms) {
        return terms.stream().anyMatch(term -> fact.contains(term) && !source.contains(term));
    }

    // 시간 표현 비교용: '그제야'를 먼저 지운 뒤 '그저께'를 '그제'로 맞춘다
    private static String timeText(String compacted) {
        return DAY_BEFORE_YESTERDAY.matcher(NOT_TIME.matcher(compacted).replaceAll(" ")).replaceAll("그제");
    }

    private static Set<String> quantities(String text) {
        Set<String> keys = new HashSet<>();
        Matcher matcher = QUANTITY.matcher(text);
        while (matcher.find()) {
            keys.add(quantityKey(matcher));
        }
        return keys;
    }

    // "값:단위" 형태. 서수 '번째'는 '번'과 같은 단위로 본다 (세 번째 ↔ 3번)
    private static String quantityKey(Matcher quantity) {
        String number = quantity.group(1);
        String value = NATIVE_VALUES.containsKey(number) ? String.valueOf(NATIVE_VALUES.get(number)) : number;
        String counter = quantity.group(2).equals("번째") ? "번" : quantity.group(2);
        return value + ":" + counter;
    }

    private static Set<String> digitValues(String text) {
        Set<String> values = new HashSet<>();
        Matcher matcher = DIGITS.matcher(text);
        while (matcher.find()) {
            values.add(matcher.group().replace(",", ""));
        }
        return values;
    }

    private static String compact(String value) {
        return value.replaceAll("\\s+", "");
    }
}
