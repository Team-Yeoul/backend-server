package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.infrastructure.entity.ChatSessionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ChatSessionRepositoryAdapter implements ChatSessionRepositoryPort {

    private final ChatSessionJpaRepository jpaRepository;

    @Override
    public ChatSession save(ChatSession session) {
        return jpaRepository.save(ChatSessionEntity.fromDomain(session)).toDomain();
    }

    @Override
    public Optional<ChatSession> findById(UUID sessionId) {
        return jpaRepository.findById(sessionId).map(ChatSessionEntity::toDomain);
    }

    @Override
    public Optional<ChatSession> findByIdForUpdate(UUID sessionId) {
        return jpaRepository.findForUpdate(sessionId).map(ChatSessionEntity::toDomain);
    }

    @Override
    public List<ChatSession> findByUserId(UUID userId) {
        return jpaRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(ChatSessionEntity::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID sessionId) {
        jpaRepository.deleteById(sessionId);
    }
}
