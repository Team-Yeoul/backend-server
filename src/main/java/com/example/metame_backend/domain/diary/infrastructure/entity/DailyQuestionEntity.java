package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "daily_questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class DailyQuestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "question_id", updatable = false, nullable = false)
    private UUID questionId;

    @Column(name = "record_id", nullable = false)
    private UUID recordId;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false)
    private QuestionType questionType;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "user_answer", columnDefinition = "TEXT")
    private String userAnswer;

    @Column(name = "emotion_tag", length = 50)
    private String emotionTag;

    @Column(name = "scene_description", columnDefinition = "TEXT")
    private String sceneDescription;

    @Column(name = "is_myself_moment", nullable = false)
    @Builder.Default
    private boolean isMyselfMoment = false;

    @Column(name = "myself_moment_desc", columnDefinition = "TEXT")
    private String myselfMomentDesc;

    @Column(name = "depth_score", nullable = false)
    private int depthScore;

    public void updateAnswer(String userAnswer, String emotionTag, String sceneDescription,
                              boolean isMyselfMoment, String myselfMomentDesc, int depthScore) {
        this.userAnswer = userAnswer;
        this.emotionTag = emotionTag;
        this.sceneDescription = sceneDescription;
        this.isMyselfMoment = isMyselfMoment;
        this.myselfMomentDesc = myselfMomentDesc;
        this.depthScore = depthScore;
    }

    public DailyQuestion toDomain() {
        return DailyQuestion.builder()
                .questionId(questionId)
                .recordId(recordId)
                .questionType(questionType)
                .questionText(questionText)
                .userAnswer(userAnswer)
                .emotionTag(emotionTag)
                .sceneDescription(sceneDescription)
                .isMyselfMoment(isMyselfMoment)
                .myselfMomentDesc(myselfMomentDesc)
                .depthScore(depthScore)
                .build();
    }
}
