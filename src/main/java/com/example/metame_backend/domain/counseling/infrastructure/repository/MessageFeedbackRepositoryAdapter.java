package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.MessageFeedbackRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.feedback.FeedbackReason;
import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;
import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageFeedbackEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MessageFeedbackRepositoryAdapter implements MessageFeedbackRepositoryPort {

    private final MessageFeedbackJpa feedbacks;

    @Override
    public MessageFeedback save(MessageFeedback feedback) {
        feedbacks.save(MessageFeedbackEntity.builder()
                .feedbackId(feedback.feedbackId()).messageId(feedback.messageId()).rating(feedback.rating())
                .reasonTags(feedback.reasonTags().stream().map(Enum::name).toArray(String[]::new))
                .feedbackText(feedback.text()).createdAt(feedback.createdAt()).updatedAt(feedback.updatedAt())
                .build());
        return feedback;
    }

    @Override
    public Optional<MessageFeedback> findByMessageId(UUID messageId) {
        return feedbacks.findByMessageId(messageId).map(MessageFeedbackRepositoryAdapter::toDomain);
    }

    @Override
    @Transactional
    public void deleteByMessageId(UUID messageId) {
        feedbacks.deleteByMessageId(messageId);
    }

    static MessageFeedback toDomain(MessageFeedbackEntity e) {
        String[] tags = e.getReasonTags() == null ? new String[0] : e.getReasonTags();
        List<FeedbackReason> reasons = Arrays.stream(tags).map(FeedbackReason::valueOf).toList();
        return new MessageFeedback(e.getFeedbackId(), e.getMessageId(), e.getRating(), reasons,
                e.getFeedbackText(), e.getCreatedAt(), e.getUpdatedAt());
    }
}
