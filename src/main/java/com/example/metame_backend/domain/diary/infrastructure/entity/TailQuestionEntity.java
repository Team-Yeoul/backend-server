package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.TailQuestion;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "tail_questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class TailQuestionEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "tail_id", updatable = false, nullable = false)
    private UUID tailId;

    @Column(name = "parent_question_id", nullable = false)
    private UUID parentQuestionId;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "user_answer", columnDefinition = "TEXT")
    private String userAnswer;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public TailQuestion toDomain() {
        return TailQuestion.builder()
                .tailId(tailId)
                .parentQuestionId(parentQuestionId)
                .questionText(questionText)
                .userAnswer(userAnswer)
                .createdAt(createdAt)
                .build();
    }

    public static TailQuestionEntity fromDomain(TailQuestion tailQuestion) {
        return TailQuestionEntity.builder()
                .tailId(tailQuestion.getTailId())
                .parentQuestionId(tailQuestion.getParentQuestionId())
                .questionText(tailQuestion.getQuestionText())
                .userAnswer(tailQuestion.getUserAnswer())
                .createdAt(tailQuestion.getCreatedAt())
                .build();
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
