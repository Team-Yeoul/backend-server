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
    private final AnswerType answerType;
    @With private final String userAnswer;
    private final List<String> userAnswerTags;
    @With private final String emotionTag;
    @With private final String sceneDescription;
    @With private final boolean isMyselfMoment;
    @With private final String myselfMomentDesc;
    private final int depthScore;

    /**
     * 기록 깊이 점수를 산출한다.
     * TAG_ONLY=1, SHORT_TEXT=2, DESCRIPTIVE=3, REASONING=4
     */
    public static int calculateDepthScore(AnswerType answerType, String userAnswer) {
        if (answerType == AnswerType.TAG || userAnswer == null || userAnswer.isBlank()) {
            return 1;
        }
        int length = userAnswer.trim().length();
        if (length <= 50) return 2;
        if (length <= 200) return 3;
        return 4;
    }
}
