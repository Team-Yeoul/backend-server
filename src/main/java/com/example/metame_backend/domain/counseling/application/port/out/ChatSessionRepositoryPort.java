package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatSession;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatSessionRepositoryPort {
    ChatSession save(ChatSession session);
    Optional<ChatSession> findById(UUID sessionId);
    List<ChatSession> findByUserId(UUID userId);
    void deleteById(UUID sessionId);
}
