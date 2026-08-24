package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.AnswerType;
import com.example.metame_backend.domain.diary.domain.DailyQuestion;
import com.example.metame_backend.domain.diary.domain.QuestionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Entity
@Table(name = "daily_questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class DailyQuestionEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "question_id", updatable = false, nullable = false)
    private UUID questionId;

    @Column(name = "record_id", nullable = false)
    private UUID recordId;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false)
    private QuestionType questionType;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(name = "answer_type", nullable = false, length = 10)
    @Builder.Default
    private AnswerType answerType = AnswerType.TEXT;

    @Column(name = "user_answer", columnDefinition = "TEXT")
    private String userAnswer;

    @Column(name = "user_answer_tags", columnDefinition = "TEXT")
    private String userAnswerTags;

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

    public List<String> getUserAnswerTagsList() {
        if (userAnswerTags == null || userAnswerTags.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(userAnswerTags.split(","))
                .map(String::trim)
                .filter(tag -> !tag.isEmpty())
                .collect(Collectors.toList());
    }

    public void setUserAnswerTagsList(List<String> tags) {
        this.userAnswerTags = (tags == null || tags.isEmpty()) ? null : String.join(",", tags);
    }

    public DailyQuestion toDomain() {
        return DailyQuestion.builder()
                .questionId(questionId)
                .recordId(recordId)
                .questionType(questionType)
                .questionText(questionText)
                .answerType(answerType)
                .userAnswer(userAnswer)
                .userAnswerTags(getUserAnswerTagsList())
                .emotionTag(emotionTag)
                .sceneDescription(sceneDescription)
                .isMyselfMoment(isMyselfMoment)
                .myselfMomentDesc(myselfMomentDesc)
                .depthScore(depthScore)
                .build();
    }

    public static DailyQuestionEntity fromDomain(DailyQuestion question) {
        DailyQuestionEntity entity = DailyQuestionEntity.builder()
                .questionId(question.getQuestionId())
                .recordId(question.getRecordId())
                .questionType(question.getQuestionType())
                .questionText(question.getQuestionText())
                .answerType(question.getAnswerType())
                .userAnswer(question.getUserAnswer())
                .emotionTag(question.getEmotionTag())
                .sceneDescription(question.getSceneDescription())
                .isMyselfMoment(question.isMyselfMoment())
                .myselfMomentDesc(question.getMyselfMomentDesc())
                .depthScore(question.getDepthScore())
                .build();
        entity.setUserAnswerTagsList(question.getUserAnswerTags());
        return entity;
    }
}
