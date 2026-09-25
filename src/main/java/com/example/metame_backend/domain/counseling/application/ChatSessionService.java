package com.example.metame_backend.domain.counseling.application;

import com.example.metame_backend.domain.counseling.infrastructure.persistence.*;
import com.example.metame_backend.domain.counseling.domain.model.ChatSession;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ChatSessionService {
    private final ChatSessionRepository chatSessionRepository;
    private final ChatBranchRepository chatBranchRepository;

    public ChatSession createSession(UUID userId, String title) {
        UUID sessionId = UUID.randomUUID();

        // 새 세션의 메인 Branch 생성
        UUID mainBranchId = UUID.randomUUID();
        ChatBranchEntity mainBranch = new ChatBranchEntity(mainBranchId, sessionId, null, null);
        chatBranchRepository.save(mainBranch);

        // 세션 생성
        ChatSessionEntity entity = new ChatSessionEntity(sessionId, userId, title, mainBranchId);
        chatSessionRepository.save(entity);

        return new ChatSession(sessionId, userId, title, mainBranchId);
    }

    @Transactional(readOnly = true)
    public ChatSession getSession(UUID sessionId) {
        ChatSessionEntity entity = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "세션을 찾을 수 없습니다."));

        return new ChatSession(entity.getSessionId(), entity.getUserId(), entity.getTitle(), entity.getActiveBranchId());
    }

    @Transactional(readOnly = true)
    public List<ChatSession> getUserSessions(UUID userId) {
        return chatSessionRepository.findByUserIdOrderByUpdatedAtDesc(userId)
                .stream()
                .map(entity -> new ChatSession(entity.getSessionId(), entity.getUserId(), entity.getTitle(), entity.getActiveBranchId()))
                .collect(Collectors.toList());
    }

    public void updateSessionTitle(UUID sessionId, String title) {
        ChatSessionEntity entity = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "세션을 찾을 수 없습니다."));

        entity.setTitle(title);
        entity.setUpdatedAt(java.time.LocalDateTime.now());
        chatSessionRepository.save(entity);
    }

    public void deleteSession(UUID sessionId) {
        chatSessionRepository.deleteById(sessionId);
    }
}
