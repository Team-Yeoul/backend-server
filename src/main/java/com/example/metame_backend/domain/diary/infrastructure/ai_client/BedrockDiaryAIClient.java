package com.example.metame_backend.domain.diary.infrastructure.ai_client;

import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ai.provider", havingValue = "bedrock")
public class BedrockDiaryAIClient implements DiaryAIPort {

    private final BedrockClaudeClient bedrockClaudeClient;

    @Override
    public String generateDailyQuestion(QuestionType questionType, String userContext) {
        return bedrockClaudeClient.invoke(buildQuestionPrompt(questionType, userContext), 512);
    }

    @Override
    public String generateTailQuestion(String parentQuestion, String parentAnswer) {
        String prompt = """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 코치입니다.
                사용자의 원 질문과 답변을 바탕으로 더 깊이 성찰할 꼬리 질문 하나를 생성해주세요.

                [원 질문] %s
                [사용자 답변] %s

                [규칙]
                1. 질문 형태로 한 문장만 작성합니다.
                2. 사용자를 판단하거나 진단하지 않습니다.
                3. 추가 설명 없이 질문만 출력합니다.
                """.formatted(parentQuestion, parentAnswer != null ? parentAnswer : "아직 답변 없음");
        return bedrockClaudeClient.invoke(prompt, 512);
    }

    @Override
    public String generateMetacogInsight(MetacogTrigger trigger) {
        if (!trigger.hasActualResult()) return "아직 실제 결과가 입력되지 않았습니다.";
        String prompt = """
                당신은 메타인지 분석 AI입니다. 사용자의 예측과 실제 결과를 비교 분석해주세요.

                [영역] %s
                [예측] 점수: %.1f, 시간: %.1f분, 만족도: %.1f
                [실제] 점수: %.1f, 시간: %.1f분, 만족도: %.1f
                [편차] 점수MAE: %.1f, 시간MAE: %.1f, 만족도MAE: %.1f

                [규칙]
                1. 100자 이내로 핵심 인사이트 한 문장을 작성합니다.
                2. 긍정적이거나 성찰을 유도하는 방향으로 작성합니다.
                3. 추가 설명 없이 한 문장만 출력합니다.
                """.formatted(
                trigger.getDomain(),
                trigger.getPredictedScore(), trigger.getPredictedTimeMin(), trigger.getPredictedSatisfaction(),
                trigger.getActualScore(), trigger.getActualTimeMin(), trigger.getActualSatisfaction(),
                trigger.getMaeScore(), trigger.getMaeTime(), trigger.getMaeSatisfaction()
        );
        return bedrockClaudeClient.invoke(prompt, 512);
    }

    private String buildQuestionPrompt(QuestionType questionType, String userContext) {
        String axis = switch (questionType) {
            case TIME_CONTEXT -> "시간 맥락 (어제·이번 주 기록 참조, 변화 탐색)";
            case GROWTH_CONTEXT -> "성장 맥락 (메타인지 트리거 결과 연동, 이해도·실력 탐색)";
            case DISCOVERY_CONTEXT -> "발견 맥락 (흥미 키워드·감정 패턴 누적, 나다움 탐색)";
        };
        return """
                당신은 메타인지 향상 다이어리 앱 '메타미'의 AI 코치입니다.
                아래 축을 기반으로 오늘의 질문 하나를 생성해주세요.

                [질문 축] %s
                [사용자 맥락] %s

                [규칙]
                1. 질문 형태로, 한 문장으로 작성합니다.
                2. 사용자가 자기 자신을 돌아볼 수 있도록 유도합니다.
                3. 추가 설명 없이 질문 한 문장만 출력합니다.
                """.formatted(axis, userContext != null ? userContext : "첫 번째 기록입니다.");
    }
}
