package com.example.metame_backend.domain.counseling.presentation.dto.response;

import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record MessageFeedbackResponse(
        UUID messageId,
        FeedbackRating rating,
        List<FeedbackReason> reasonTags,
        String text,
        LocalDateTime updatedAt
) {
    public static MessageFeedbackResponse of(MessageFeedback feedback) {
        return new MessageFeedbackResponse(feedback.messageId(), feedback.rating(), feedback.reasonTags(),
                feedback.text(), feedback.updatedAt());
    }
}
