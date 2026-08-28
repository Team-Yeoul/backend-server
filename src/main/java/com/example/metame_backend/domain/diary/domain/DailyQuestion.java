package com.example.metame_backend.domain.diary.domain;

import lombok.Builder;
import lombok.Getter;
import lombok.With;

import java.util.List;
import java.util.UUID;

@Getter
@Builder
public class DailyQuestion {

    private final UUID questionId;
    private final UUID recordId;
    private final QuestionType questionType;
    private final String questionText;
    @With private final AnswerType answerType;
    @With private final String userAnswer;
    @With private final List<String> userAnswerTags;
    @With private final String emotionTag;
    @With private final String sceneDescription;
    @With private final boolean isMyselfMoment;
    @With private final String myselfMomentDesc;
    private final int depthScore;

    /**
     * 기록 깊이 점수를 산출한다.
     * 태그만=1, 단답=2, 서술=3, 사고과정포함=4
     */
    public static int calculateDepthScore(String userAnswer) {
        if (userAnswer == null || userAnswer.isBlank()) {
            return 1;
        }
        int length = userAnswer.trim().length();
        if (length <= 50) return 2;
        if (length <= 200) return 3;
        return 4;
    }

    public DailyQuestion updateAnswer(AnswerType answerType, String userAnswer, List<String> userAnswerTags,
                                       String emotionTag, String sceneDescription,
                                       boolean isMyselfMoment, String myselfMomentDesc, int depthScore) {
        return DailyQuestion.builder()
                .questionId(questionId)
                .recordId(recordId)
                .questionType(questionType)
                .questionText(questionText)
                .answerType(answerType)
                .userAnswer(userAnswer)
                .userAnswerTags(userAnswerTags)
                .emotionTag(emotionTag)
                .sceneDescription(sceneDescription)
                .isMyselfMoment(isMyselfMoment)
                .myselfMomentDesc(myselfMomentDesc)
                .depthScore(depthScore)
                .build();
    }
}
