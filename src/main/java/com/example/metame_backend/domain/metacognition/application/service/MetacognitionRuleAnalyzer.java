package com.example.metame_backend.domain.metacognition.application.service;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionLens;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

@Component
public class MetacognitionRuleAnalyzer {

    private static final Pattern DEPTH_THREE_PATTERN = Pattern.compile(
            ".*(해석.*(핑계|방어|합리화|왜곡|과장|회피|정당화)|" +
                    "(핑계|방어기제|합리화|왜곡|과장|회피|정당화).*일 수|" +
                    "검증.*(해야|해봐야)|" +
                    "내.*해석.*한계|" +
                    "자기 이미지.*(실제|행동)|" +
                    "우월감.*일 수).*"
    );

    public List<MetacognitionTag> analyze(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        String normalized = text.trim();
        Map<MetacognitionLens, Candidate> candidates = new EnumMap<>(MetacognitionLens.class);

        addIfMatches(candidates, normalized, MetacognitionLens.EMOTION,
                List.of("불안", "화가", "화났", "슬펐", "우울", "두려", "긴장", "찝찝", "기분", "감정", "심장", "몸이", "답답"),
                "감정 또는 신체 신호가 판단에 개입한 정황이 있습니다.", null);
        addIfMatches(candidates, normalized, MetacognitionLens.SOCIAL_COMPARISON,
                List.of("비교", "친구보다", "남들보다", "등수", "순위", "우월", "초라", "뒤처"),
                "타인과의 우열 프레임을 자각했습니다.", null);
        addIfMatches(candidates, normalized, MetacognitionLens.STRATEGY_REGULATION,
                List.of("다음에는", "방법", "전략", "계획", "수정", "바꿔", "먼저", "나눠서", "실천", "오답", "검증"),
                "자기 상태를 바탕으로 행동이나 판단 방식을 조절하려 합니다.", null);
        addIfMatches(candidates, normalized, MetacognitionLens.MOTIVATION,
                List.of("원해서", "원하는", "인정", "칭찬", "실망", "보상", "두려워서", "이유는", "동기"),
                "표면적 이유와 실제 동기를 구분하려는 표현이 있습니다.", null);
        addIfMatches(candidates, normalized, MetacognitionLens.VALUE_ALIGNMENT,
                List.of("가치", "원칙", "정직", "부끄", "후회", "삶의 방향", "중요하게 여긴", "신념"),
                "행동과 표방 가치의 일치 여부를 점검했습니다.", "value_over_motivation");
        addIfMatches(candidates, normalized, MetacognitionLens.SYSTEM_ATTRIBUTION,
                List.of("환경", "구조", "제도", "상황", "시간표", "시스템", "통제", "내 탓", "개인 탓"),
                "개인 요인과 구조/환경 요인을 나누어 보려는 표현이 있습니다.", "system_over_social_perspective");
        addIfMatches(candidates, normalized, MetacognitionLens.EPISTEMIC_HUMILITY,
                List.of("확실하지", "모르겠", "단정", "근거", "열어두", "판단 보류", "성급", "아닐 수도"),
                "자기 판단의 확실성과 근거를 점검했습니다.", null);
        addIfMatches(candidates, normalized, MetacognitionLens.FUTURE_PROJECTION,
                List.of("앞으로", "미래", "결과가", "나중에", "이어질", "될 것", "될지", "시뮬레이션"),
                "현재 선택의 미래 결과를 시뮬레이션했습니다.", "strategy_over_future_projection");
        addIfMatches(candidates, normalized, MetacognitionLens.COUNTERFACTUAL,
                List.of("했다면", "였다면", "않았다면", "다르게", "그때", "만약"),
                "다른 선택의 가능성을 비교했습니다.", "pattern_over_counterfactual");
        addIfMatches(candidates, normalized, MetacognitionLens.SOCIAL_PERSPECTIVE,
                List.of("상대 입장", "그 사람 입장", "타인 입장", "상대가 보기엔", "부모님 입장", "친구 입장"),
                "타인의 관점에서 자신을 재조명했습니다.", null);
        addIfMatches(candidates, normalized, MetacognitionLens.TIME_PATTERN,
                List.of("항상", "매번", "반복", "패턴", "전에도", "지난번", "계속", "습관"),
                "과거 반복 패턴과 현재 경험을 연결했습니다.", "pattern_over_counterfactual");

        applyTieBreakRules(candidates, normalized);

        return candidates.values().stream()
                .map(candidate -> toTag(candidate, normalized))
                .sorted(Comparator.comparing(tag -> tag.getLens().ordinal()))
                .toList();
    }

    private void addIfMatches(
            Map<MetacognitionLens, Candidate> candidates,
            String text,
            MetacognitionLens lens,
            List<String> keywords,
            String reason,
            String tieBreakRule
    ) {
        List<String> evidence = keywords.stream()
                .filter(text::contains)
                .limit(3)
                .toList();
        if (!evidence.isEmpty()) {
            candidates.put(lens, new Candidate(lens, evidence, reason, tieBreakRule));
        }
    }

    private void applyTieBreakRules(Map<MetacognitionLens, Candidate> candidates, String text) {
        if (candidates.containsKey(MetacognitionLens.MOTIVATION)
                && candidates.containsKey(MetacognitionLens.VALUE_ALIGNMENT)
                && containsAny(text, "가치", "원칙", "정직", "부끄", "후회", "삶의 방향", "신념")) {
            candidates.remove(MetacognitionLens.MOTIVATION);
            candidates.get(MetacognitionLens.VALUE_ALIGNMENT).conflicts.add(MetacognitionLens.MOTIVATION);
        }
        if (candidates.containsKey(MetacognitionLens.STRATEGY_REGULATION)
                && candidates.containsKey(MetacognitionLens.FUTURE_PROJECTION)
                && containsAny(text, "방법", "전략", "계획", "수정", "바꿔", "먼저", "실천")) {
            candidates.remove(MetacognitionLens.FUTURE_PROJECTION);
            candidates.get(MetacognitionLens.STRATEGY_REGULATION).conflicts.add(MetacognitionLens.FUTURE_PROJECTION);
        }
        if (candidates.containsKey(MetacognitionLens.SYSTEM_ATTRIBUTION)
                && candidates.containsKey(MetacognitionLens.SOCIAL_PERSPECTIVE)
                && containsAny(text, "환경", "구조", "제도", "상황", "시간표", "시스템")) {
            candidates.remove(MetacognitionLens.SOCIAL_PERSPECTIVE);
            candidates.get(MetacognitionLens.SYSTEM_ATTRIBUTION).conflicts.add(MetacognitionLens.SOCIAL_PERSPECTIVE);
        }
        if (candidates.containsKey(MetacognitionLens.TIME_PATTERN)
                && candidates.containsKey(MetacognitionLens.COUNTERFACTUAL)
                && containsAny(text, "항상", "매번", "반복", "패턴", "전에도", "지난번", "계속")) {
            candidates.remove(MetacognitionLens.COUNTERFACTUAL);
            candidates.get(MetacognitionLens.TIME_PATTERN).conflicts.add(MetacognitionLens.COUNTERFACTUAL);
        }
        if (candidates.containsKey(MetacognitionLens.SOCIAL_COMPARISON)
                && candidates.containsKey(MetacognitionLens.SOCIAL_PERSPECTIVE)
                && containsAny(text, "비교", "등수", "순위", "우월", "초라", "뒤처")) {
            candidates.remove(MetacognitionLens.SOCIAL_PERSPECTIVE);
            candidates.get(MetacognitionLens.SOCIAL_COMPARISON).conflicts.add(MetacognitionLens.SOCIAL_PERSPECTIVE);
        }
    }

    private MetacognitionTag toTag(Candidate candidate, String text) {
        int depth = calculateDepth(candidate.lens, text);
        boolean somaticTrigger = candidate.lens == MetacognitionLens.EMOTION
                && containsAny(text, "심장", "몸이", "답답", "손", "머리", "배가");
        double psychologicalScore = depth * candidate.lens.getImportanceWeight();
        double observedScore = psychologicalScore * candidate.lens.getReliabilityWeight();
        double confidence = Math.max(0.45, Math.min(0.95, candidate.lens.getReliabilityWeight() * 0.85 + 0.1));
        return MetacognitionTag.builder()
                .lens(candidate.lens)
                .depth(depth)
                .depthReason(candidate.reason)
                .evidenceSpans(candidate.evidence.stream().map(keyword -> evidenceSpan(text, keyword)).toList())
                .somaticTrigger(somaticTrigger)
                .conflictLenses(candidate.conflicts)
                .tieBreakRule(candidate.tieBreakRule)
                .llmConfidence(round(confidence))
                .calibratedConfidence(null)
                .importanceWeight(candidate.lens.getImportanceWeight())
                .reliabilityWeight(candidate.lens.getReliabilityWeight())
                .psychologicalScore(round(psychologicalScore))
                .observedScore(round(observedScore))
                .needsHumanReview(candidate.lens.getReliabilityWeight() <= 0.5 || confidence < 0.7)
                .build();
    }

    private int calculateDepth(MetacognitionLens lens, String text) {
        if (DEPTH_THREE_PATTERN.matcher(text).matches()) {
            return 3;
        }
        if (containsAny(text, "때문에", "그래서", "영향", "깨달", "알았다", "구분", "평가", "점검", "일치", "불일치")) {
            return 2;
        }
        if (lens == MetacognitionLens.EMOTION && containsAny(text, "불안", "화가", "슬펐", "기분", "감정")) {
            return 1;
        }
        return 1;
    }

    private String evidenceSpan(String text, String keyword) {
        int index = text.indexOf(keyword);
        if (index < 0) {
            return keyword;
        }
        int start = Math.max(0, index - 30);
        int end = Math.min(text.length(), index + keyword.length() + 30);
        return text.substring(start, end);
    }

    private boolean containsAny(String text, String... keywords) {
        return Arrays.stream(keywords).anyMatch(text::contains);
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static class Candidate {
        private final MetacognitionLens lens;
        private final List<String> evidence;
        private final String reason;
        private final String tieBreakRule;
        private final List<MetacognitionLens> conflicts = new ArrayList<>();

        private Candidate(MetacognitionLens lens, List<String> evidence, String reason, String tieBreakRule) {
            this.lens = lens;
            this.evidence = evidence;
            this.reason = reason;
            this.tieBreakRule = tieBreakRule;
        }
    }
}
