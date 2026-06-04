package com.example.metame_backend.domain.diary.infrastructure.entity;

import com.example.metame_backend.domain.diary.domain.TailQuestion;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "tail_questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class TailQuestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "tail_id", updatable = false, nullable = false)
    private UUID tailId;

    @Column(name = "parent_question_id", nullable = false)
    private UUID parentQuestionId;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "user_answer", columnDefinition = "TEXT")
    private String userAnswer;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void updateUserAnswer(String userAnswer) {
        this.userAnswer = userAnswer;
    }

    public TailQuestion toDomain() {
        return TailQuestion.builder()
                .tailId(tailId)
                .parentQuestionId(parentQuestionId)
                .questionText(questionText)
                .userAnswer(userAnswer)
                .createdAt(createdAt)
                .build();
    }
}
