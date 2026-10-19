package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.MessageRevision;
import com.example.metame_backend.domain.counseling.domain.MessageGeneration;
import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatMessageEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageRevisionEntity;
import com.example.metame_backend.domain.counseling.infrastructure.entity.MessageGenerationEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ChatMessageRepositoryAdapter implements ChatMessageRepositoryPort {

    private final ChatMessageJpaRepository messageJpaRepository;
    private final MessageRevisionJpaRepository revisionJpaRepository;
    private final MessageGenerationJpaRepository generationJpaRepository;

    @Override
    public List<MessageRevision> findRevisionsByIds(Collection<UUID> revisionIds) {
        return revisionJpaRepository.findAllById(revisionIds).stream()
                .map(MessageRevisionEntity::toDomain).toList();
    }

    @Override
    public List<MessageGeneration> findGenerationsByIds(Collection<UUID> generationIds) {
        return generationJpaRepository.findAllById(generationIds).stream()
                .map(MessageGenerationEntity::toDomain).toList();
    }

    @Override
    public ChatMessage save(ChatMessage message) {
        return messageJpaRepository.save(ChatMessageEntity.fromDomain(message)).toDomain();
    }

    @Override
    public Optional<ChatMessage> findById(UUID messageId) {
        return messageJpaRepository.findById(messageId).map(ChatMessageEntity::toDomain);
    }

    @Override
    public List<ChatMessage> findByBranchId(UUID branchId) {
        return messageJpaRepository.findByBranchIdOrderByCreatedAtAsc(branchId).stream()
                .map(ChatMessageEntity::toDomain)
                .toList();
    }

    @Override
    public List<ChatMessage> findBySideThreadId(UUID sideThreadId) {
        return messageJpaRepository.findBySideThreadIdOrderByCreatedAtAsc(sideThreadId).stream()
                .map(ChatMessageEntity::toDomain)
                .toList();
    }

    @Override
    public MessageRevision saveRevision(MessageRevision revision) {
        return revisionJpaRepository.save(MessageRevisionEntity.fromDomain(revision)).toDomain();
    }

    @Override
    public Optional<MessageRevision> findRevisionById(UUID revisionId) {
        return revisionJpaRepository.findById(revisionId).map(MessageRevisionEntity::toDomain);
    }

    @Override
    public List<MessageRevision> findRevisionsByMessageId(UUID messageId) {
        return revisionJpaRepository.findByMessageIdOrderByRevisionNoAsc(messageId).stream()
                .map(MessageRevisionEntity::toDomain)
                .toList();
    }

    @Override
    public MessageGeneration saveGeneration(MessageGeneration generation) {
        return generationJpaRepository.save(MessageGenerationEntity.fromDomain(generation)).toDomain();
    }

    @Override
    public Optional<MessageGeneration> findGenerationById(UUID generationId) {
        return generationJpaRepository.findById(generationId).map(MessageGenerationEntity::toDomain);
    }

    @Override
    public List<MessageGeneration> findGenerationsByMessageId(UUID messageId) {
        return generationJpaRepository.findByMessageIdOrderByGenerationNoAsc(messageId).stream()
                .map(MessageGenerationEntity::toDomain)
                .toList();
    }
}
