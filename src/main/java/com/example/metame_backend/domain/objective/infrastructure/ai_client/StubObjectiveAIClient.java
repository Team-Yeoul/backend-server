package com.example.metame_backend.domain.objective.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAIPort;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "stub")
public class StubObjectiveAIClient implements ObjectiveAIPort {

    // MonsterCode(=태그) 값과 대응되는 키워드. 10개 MVP 몬스터만 다룸 — STEP2 몬스터는 MonsterCode에도 없음.
    private static final Map<MonsterCode, List<String>> TAG_KEYWORDS = Map.ofEntries(
            Map.entry(MonsterCode.EXTERNAL_BLAME, List.of("때문에", "탓")),
            Map.entry(MonsterCode.SELF_BLAME, List.of("내가 왜", "내 잘못")),
            Map.entry(MonsterCode.OVERGENERALIZATION, List.of("항상", "매번")),
            Map.entry(MonsterCode.CATASTROPHIZING, List.of("망할 것 같다", "큰일 날 것 같다")),
            Map.entry(MonsterCode.EMOTION_SURGE, List.of("갑자기 화나", "확 짜증")),
            Map.entry(MonsterCode.EMOTION_SUPPRESSION, List.of("괜찮은 척", "참았다")),
            Map.entry(MonsterCode.EMOTION_AVOIDANCE, List.of("피했다", "외면했다")),
            Map.entry(MonsterCode.PROCRASTINATION, List.of("나중에 하자", "미뤘다")),
            Map.entry(MonsterCode.VALIDATION_SEEKING, List.of("인정받고 싶어서", "눈치")),
            Map.entry(MonsterCode.SELF_PATTERN_AWARENESS, List.of("내 패턴", "돌이켜보니"))
    );

    @Override
    public ObjectiveAnalysisResult analyze(String originalEmotion) {
        log.warn("[STUB] Objective analysis fallback used");
        String text = originalEmotion == null ? "" : originalEmotion;

        Map<MonsterCode, Integer> tagOccurrences = new LinkedHashMap<>();
        TAG_KEYWORDS.forEach((tag, keywords) -> {
            int count = keywords.stream().mapToInt(keyword -> countOccurrences(text, keyword)).sum();
            if (count > 0) {
                tagOccurrences.put(tag, count);
            }
        });

        String objectiveFact = "관찰된 사실: " + text;
        return new ObjectiveAnalysisResult(objectiveFact, tagOccurrences);
    }

    private int countOccurrences(String text, String keyword) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(keyword, index)) != -1) {
            count++;
            index += keyword.length();
        }
        return count;
    }
}
