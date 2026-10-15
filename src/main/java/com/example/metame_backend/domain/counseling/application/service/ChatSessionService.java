package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.CreateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.UpdateChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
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
public class ChatSessionService implements CreateChatSessionUseCase, GetChatSessionUseCase, UpdateChatSessionUseCase {

    private final ChatSessionRepositoryPort chatSessionRepository;
    private final ChatBranchRepositoryPort chatBranchRepository;

    @Override
    @Transactional
    public ChatSession createSession(UUID userId, String title) {
        UUID sessionId = UUID.randomUUID();
        UUID mainBranchId = UUID.randomUUID();

        // 세션 먼저 생성 및 저장 (active_branch_id는 FK 제약이 없으므로 미리 설정 가능)
        ChatSession session = ChatSession.builder()
                .sessionId(sessionId)
                .userId(userId)
                .title(title)
                .activeBranchId(mainBranchId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        ChatSession savedSession = chatSessionRepository.save(session);

        // 메인 브랜치 생성 및 저장 (세션이 존재한 후 저장)
        ChatBranch mainBranch = ChatBranch.builder()
                .branchId(mainBranchId)
                .sessionId(sessionId)
                .parentBranchId(null)
                .forkMessageId(null)
                .createdAt(LocalDateTime.now())
                .build();
        chatBranchRepository.save(mainBranch);

        log.info("Chat session created: userId={}, sessionId={}, mainBranchId={}", userId, sessionId, mainBranchId);
        return savedSession;
    }

    @Override
    public ChatSession getSession(UUID userId, UUID sessionId) {
        return findSessionByIdAndUserId(sessionId, userId);
    }

    @Override
    public List<ChatSession> listUserSessions(UUID userId) {
        return chatSessionRepository.findByUserId(userId);
    }

    @Override
    @Transactional
    public void updateSession(UUID userId, UUID sessionId, String title) {
        ChatSession session = findSessionByIdAndUserId(sessionId, userId);
        ChatSession updated = session.updateTitle(title, LocalDateTime.now());
        chatSessionRepository.save(updated);
        log.info("Chat session updated: userId={}, sessionId={}, title={}", userId, sessionId, title);
    }

    @Override
    @Transactional
    public void deleteSession(UUID userId, UUID sessionId) {
        findSessionByIdAndUserId(sessionId, userId);
        chatSessionRepository.deleteById(sessionId);
        log.info("Chat session deleted: userId={}, sessionId={}", userId, sessionId);
    }

    private ChatSession findSessionByIdAndUserId(UUID sessionId, UUID userId) {
        ChatSession session = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "상담 세션을 찾을 수 없습니다."));
        if (!session.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return session;
    }
}
