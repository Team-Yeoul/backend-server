package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageFeedbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MessageFeedbackJpa extends JpaRepository<MessageFeedbackEntity, UUID> {

    Optional<MessageFeedbackEntity> findByMessageId(UUID messageId);

    void deleteByMessageId(UUID messageId);
}
