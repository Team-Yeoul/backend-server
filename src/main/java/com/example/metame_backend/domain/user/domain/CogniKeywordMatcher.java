package com.example.metame_backend.domain.user.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 온보딩 답변에서 단어를 찾아 연관된 몬스터 코드의 점수(등장 횟수)와 근거 단어를 만든다.
 * <p>
 * 표(단어 → 몬스터 코드 목록)는 {@link CogniKeywords}에서 받는다. 같은 단어가 여러 번 나오면 그 횟수만큼 센다.
 */
public final class CogniKeywordMatcher {

    private CogniKeywordMatcher() {
    }

    /**
     * @param counts  몬스터 코드 → 매칭 횟수 (0보다 큰 값만)
     * @param reasons 몬스터 코드 → 매칭된 단어 목록 (표 순서)
     */
    public record Match(Map<String, Integer> counts, Map<String, List<String>> reasons) {

        public boolean isEmpty() {
            return counts.isEmpty();
        }
    }

    public static Match match(String text, Map<String, List<String>> keywordToCodes) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, List<String>> reasons = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            return new Match(counts, reasons);
        }
        keywordToCodes.forEach((keyword, codes) -> {
            int hits = countOccurrences(text, keyword);
            if (hits == 0) {
                return;
            }
            for (String code : codes) {
                counts.merge(code, hits, Integer::sum);
                reasons.computeIfAbsent(code, key -> new ArrayList<>()).add(keyword);
            }
        });
        return new Match(counts, reasons);
    }

    private static int countOccurrences(String text, String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return 0;
        }
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(keyword, index)) != -1) {
            count++;
            index += keyword.length();
        }
        return count;
    }
}
