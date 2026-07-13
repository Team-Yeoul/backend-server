package com.example.metame_backend.domain.objective.application.service;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionLens;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ObjectiveCatalogPolicy {

    public List<Map<String, Object>> recommendMonsters(MetacognitionSummary summary) {
        if (summary == null || summary.getTags().isEmpty()) {
            return List.of();
        }
        return summary.getTags().stream()
                .filter(tag -> tag.getDepth() >= 2)
                .sorted(Comparator.comparingDouble(MetacognitionTag::getPsychologicalScore).reversed())
                .limit(3)
                .map(tag -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("lens", tag.getLens().name());
                    item.put("lens_name", tag.getLens().getDisplayName());
                    item.put("monster_code", monsterCodeOf(tag.getLens()));
                    item.put("monster_name", monsterNameOf(tag.getLens()));
                    item.put("depth", tag.getDepth());
                    item.put("rarity", rarityOf(tag, summary).name());
                    item.put("eligible", summary.isBadgeEligible() || tag.getDepth() >= 3);
                    item.put("reason", tag.getDepthReason());
                    return item;
                })
                .toList();
    }

    private String monsterCodeOf(MetacognitionLens lens) {
        return switch (lens) {
            case EMOTION -> "EMOTION_RADAR";
            case SOCIAL_COMPARISON -> "COMPARISON_MIRROR";
            case STRATEGY_REGULATION -> "STRATEGY_ARCHITECT";
            case MOTIVATION -> "MOTIVE_DIVER";
            case VALUE_ALIGNMENT -> "VALUE_COMPASS";
            case SYSTEM_ATTRIBUTION -> "SYSTEM_MAPPER";
            case EPISTEMIC_HUMILITY -> "JUDGMENT_HOLDER";
            case FUTURE_PROJECTION -> "FUTURE_SIMULATOR";
            case COUNTERFACTUAL -> "COUNTERFACTUAL_TRAVELER";
            case SOCIAL_PERSPECTIVE -> "PERSPECTIVE_SWITCHER";
            case TIME_PATTERN -> "PATTERN_TRACKER";
        };
    }

    private String monsterNameOf(MetacognitionLens lens) {
        return switch (lens) {
            case EMOTION -> "감정 레이더";
            case SOCIAL_COMPARISON -> "비교 거울";
            case STRATEGY_REGULATION -> "전략 설계자";
            case MOTIVATION -> "동기 잠수부";
            case VALUE_ALIGNMENT -> "가치 나침반";
            case SYSTEM_ATTRIBUTION -> "시스템 지도 제작자";
            case EPISTEMIC_HUMILITY -> "판단 보류자";
            case FUTURE_PROJECTION -> "미래 시뮬레이터";
            case COUNTERFACTUAL -> "반사실 여행자";
            case SOCIAL_PERSPECTIVE -> "관점 전환자";
            case TIME_PATTERN -> "패턴 추적자";
        };
    }

    private MonsterRarity rarityOf(MetacognitionTag tag, MetacognitionSummary summary) {
        if (tag.getDepth() >= 3 && summary.getConfidence() != null && summary.getConfidence() >= 0.7) {
            return MonsterRarity.LEGENDARY;
        }
        if (tag.getDepth() >= 3) {
            return MonsterRarity.EPIC;
        }
        if (summary.isBadgeEligible()) {
            return MonsterRarity.RARE;
        }
        return MonsterRarity.UNCOMMON;
    }
}
