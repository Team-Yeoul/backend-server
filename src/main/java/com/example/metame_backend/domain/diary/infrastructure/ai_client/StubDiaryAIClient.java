package com.example.metame_backend.domain.diary.infrastructure.ai_client;

import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "stub", matchIfMissing = true)
public class StubDiaryAIClient implements DiaryAIPort {

    @Override
    public String generateDailyQuestion(QuestionType questionType, String userContext) {
        log.warn("[STUB] DiaryAI 미연동 — 실제 LLM 호출로 교체 필요");
        return switch (questionType) {
            case TIME_CONTEXT -> "어제와 오늘을 비교했을 때, 가장 달라진 점은 무엇인가요?";
            case GROWTH_CONTEXT -> "오늘 자신의 실제 이해도와 예상 이해도가 얼마나 일치했나요?";
            case DISCOVERY_CONTEXT -> "오늘 무의식적으로 가장 많이 떠올린 주제나 사람이 있었나요?";
        };
    }

    @Override
    public String generateTailQuestion(String parentQuestion, String parentAnswer) {
        log.warn("[STUB] DiaryAI 미연동 — 실제 LLM 호출로 교체 필요");
        if (parentAnswer == null || parentAnswer.isBlank()) {
            return "이 질문에 답한다면 가장 먼저 떠오르는 장면은 무엇인가요?";
        }
        return "그 답변이 지금의 나를 설명한다고 느낀 이유는 무엇인가요?";
    }

    @Override
    public String generateMetacogInsight(MetacogTrigger trigger) {
        log.warn("[STUB] DiaryAI 미연동 — 실제 LLM 호출로 교체 필요");
        if (!trigger.hasActualResult()) {
            return "아직 실제 결과가 입력되지 않았습니다.";
        }
        double scorePts = trigger.getActualScore() - trigger.getPredictedScore();
        double timePct = (trigger.getActualTimeMin() - trigger.getPredictedTimeMin())
                / Math.max(trigger.getPredictedTimeMin(), 1.0) * 100.0;
        return String.format("점수 편차 %+.1f점, 소요 시간 편차 %+.1f%%입니다. 이 영역에서의 자기 인식을 점검해보세요.",
                scorePts, timePct);
    }

}
