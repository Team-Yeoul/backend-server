package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.QuestionType;

public interface DiaryAIPort {

    String generateDailyQuestion(QuestionType questionType, String userContext);


    record DailyQuestionResult(
        QuestionType questionType,
        String questionText
) {}

default DailyQuestionResult generateDailyQuestionResult(
        QuestionType questionType,
        String userContext
) {
    return new DailyQuestionResult(
            questionType,
            generateDailyQuestion(questionType, userContext)
    );
}

    String generateTailQuestion(String parentQuestion, String parentAnswer);

    String generateMetacogInsight(MetacogTrigger trigger);

    default double calculateBettingErrorMargin(MetacogTrigger trigger) {
        double scoreError = trigger.getMaeScore() != null ? trigger.getMaeScore() : 0.0;
        double timeError = trigger.getMaeTime() != null ? trigger.getMaeTime() : 0.0;
        double satisfactionError = trigger.getMaeSatisfaction() != null ? trigger.getMaeSatisfaction() : 0.0;
        return (scoreError + timeError + satisfactionError) / 3.0;
    }
}
