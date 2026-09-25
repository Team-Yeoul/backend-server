package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.CreateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatSessionService implements CreateChatSessionUseCase, GetChatSessionUseCase {

    private final ChatSessionRepositoryPort chatSessionRepository;

    @Override
    @Transactional
    public ChatSession createSession(UUID userId, String title) {
        ChatSession session = ChatSession.builder()
                .sessionId(UUID.randomUUID())
                .userId(userId)
                .title(title)
                .activeBranchId(UUID.randomUUID()) // main branch ID
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ChatSession saved = chatSessionRepository.save(session);
        log.info("Chat session created: userId={}, sessionId={}", userId, saved.getSessionId());
        return saved;
    }

    @Override
    public ChatSession getSession(UUID sessionId) {
        return chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "상담 세션을 찾을 수 없습니다."));
    }

    @Override
    public List<ChatSession> listUserSessions(UUID userId) {
        return chatSessionRepository.findByUserId(userId);
    }
}
