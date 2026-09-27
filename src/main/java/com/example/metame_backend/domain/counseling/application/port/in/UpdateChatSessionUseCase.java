package com.example.metame_backend.domain.counseling.application.port.in;

import java.util.UUID;

public interface UpdateChatSessionUseCase {
    void updateSession(UUID sessionId, String title);
    void deleteSession(UUID sessionId);
}
