package com.example.metame_backend.domain.counseling.infrastructure.entity;

import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ai_message_feedbacks")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MessageFeedbackEntity {

    @Id
    @Column(name = "feedback_id", columnDefinition = "uuid")
    private UUID feedbackId;

    @Column(name = "message_id", nullable = false, unique = true, columnDefinition = "uuid")
    private UUID messageId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeedbackRating rating;

    // V15의 TEXT[] 열. 값은 FeedbackReason 이름이다
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "reason_tags")
    private String[] reasonTags;

    @Column(name = "feedback_text", columnDefinition = "text")
    private String feedbackText;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
