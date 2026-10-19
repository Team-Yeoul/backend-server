package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.MessageGeneration;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface ChatMessageRepositoryPort {
    ChatMessage save(ChatMessage message);
    Optional<ChatMessage> findById(UUID messageId);
    List<ChatMessage> findByBranchId(UUID branchId);
    List<ChatMessage> findBySideThreadId(UUID sideThreadId);

    MessageRevision saveRevision(MessageRevision revision);
    Optional<MessageRevision> findRevisionById(UUID revisionId);
    List<MessageRevision> findRevisionsByMessageId(UUID messageId);

    MessageGeneration saveGeneration(MessageGeneration generation);
    Optional<MessageGeneration> findGenerationById(UUID generationId);
    List<MessageGeneration> findGenerationsByMessageId(UUID messageId);

    List<MessageRevision> findRevisionsByIds(Collection<UUID> revisionIds);
    List<MessageGeneration> findGenerationsByIds(Collection<UUID> generationIds);
}
