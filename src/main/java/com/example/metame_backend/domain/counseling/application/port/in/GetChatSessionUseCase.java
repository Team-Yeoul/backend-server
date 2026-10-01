package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.ChatSession;

import java.util.List;
import java.util.UUID;

public interface GetChatSessionUseCase {
    ChatSession getSession(UUID userId, UUID sessionId);
    List<ChatSession> listUserSessions(UUID userId);
}
