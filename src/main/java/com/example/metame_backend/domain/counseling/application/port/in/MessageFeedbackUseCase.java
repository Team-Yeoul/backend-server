package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackRating;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageFeedbackUseCase {

    /** AI 답변에 피드백을 남기거나 덮어쓴다. */
    MessageFeedback save(UUID userId, UUID sessionId, UUID messageId, FeedbackRating rating,
                         List<FeedbackReason> reasonTags, String text);

    Optional<MessageFeedback> find(UUID userId, UUID sessionId, UUID messageId);

    void delete(UUID userId, UUID sessionId, UUID messageId);
}
