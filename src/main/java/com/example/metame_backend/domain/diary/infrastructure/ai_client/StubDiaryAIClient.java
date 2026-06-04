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
    public String generateTailQuestion(String parentQuestionText, String userAnswer) {
        log.warn("[STUB] DiaryAI 미연동 — 실제 LLM 호출로 교체 필요");
        return "왜 그렇게 느꼈다고 생각하나요? 그 감정의 근원이 무엇인지 한번 생각해보세요.";
    }

    @Override
    public String generateMetacogInsight(MetacogTrigger trigger) {
        log.warn("[STUB] DiaryAI 미연동 — 실제 LLM 호출로 교체 필요");
        if (!trigger.hasActualResult()) {
            return "아직 실제 결과가 입력되지 않았습니다.";
        }
        double avgMae = trigger.getAverageMae();
        if (avgMae <= 10.0) {
            return "예측과 실제가 잘 일치했습니다. 당신의 메타인지가 발전하고 있어요!";
        }
        return String.format("평균 %.1f%%의 예측 편차가 발생했습니다. 이 영역에서의 자기 인식을 점검해보세요.", avgMae);
    }

    @Override
    public double calculateBettingErrorMargin(MetacogTrigger trigger) {
        log.warn("[STUB] DiaryAI 미연동 — 실제 LLM 호출로 교체 필요");
        return trigger.getAverageMae();
    }
}
