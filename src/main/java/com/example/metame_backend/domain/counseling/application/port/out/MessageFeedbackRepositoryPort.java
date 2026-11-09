package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.feedback.MessageFeedback;

import java.util.Optional;
import java.util.UUID;

public interface MessageFeedbackRepositoryPort {

    MessageFeedback save(MessageFeedback feedback);

    Optional<MessageFeedback> findByMessageId(UUID messageId);

    void deleteByMessageId(UUID messageId);
}
