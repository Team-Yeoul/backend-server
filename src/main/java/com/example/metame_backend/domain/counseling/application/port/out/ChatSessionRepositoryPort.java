package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.ChatSession;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatSessionRepositoryPort {
    ChatSession save(ChatSession session);
    Optional<ChatSession> findById(UUID sessionId);
    /** 비관적 잠금(SELECT ... FOR UPDATE)으로 세션을 조회한다. 개수 제한 검사와 생성은 이 잠금 안에서 한다. */
    Optional<ChatSession> findByIdForUpdate(UUID sessionId);
    List<ChatSession> findByUserId(UUID userId);
    void deleteById(UUID sessionId);
}
