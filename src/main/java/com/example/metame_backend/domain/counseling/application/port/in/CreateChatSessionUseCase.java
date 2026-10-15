package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.ChatSession;

import java.util.UUID;

public interface CreateChatSessionUseCase {
    ChatSession createSession(UUID userId, String title);
}
