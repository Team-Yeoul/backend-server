package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.QuestionType;

public interface DiaryAIPort {

    String generateDailyQuestion(QuestionType questionType, String userContext);

    String generateTailQuestion(String parentQuestionText, String userAnswer);

    String generateMetacogInsight(MetacogTrigger trigger);

    double calculateBettingErrorMargin(MetacogTrigger trigger);
}
