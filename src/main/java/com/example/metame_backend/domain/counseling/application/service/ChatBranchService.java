package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatBranchRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatMessageRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatMessage;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSession;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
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
public class ChatBranchService implements ChatBranchUseCase {

    private final ChatBranchRepositoryPort chatBranchRepository;
    private final ChatMessageRepositoryPort chatMessageRepository;
    private final ChatSessionRepositoryPort chatSessionRepository;
    private final GetChatSessionUseCase getChatSessionUseCase;
    private final SendChatMessageUseCase chatMessages;

    @Override
    @Transactional
    public ChatBranch createBranch(UUID userId, UUID sessionId, UUID forkMessageId) {
        ChatMessage forkMessage = loadForkMessage(userId, sessionId, forkMessageId);
        return createBranchAt(sessionId, forkMessage);
    }

    @Override
    @Transactional
    public RegenerationResult createRegenerationBranch(UUID userId, UUID sessionId, UUID forkMessageId, String reply) {
        ChatMessage forkMessage = loadForkMessage(userId, sessionId, forkMessageId);
        if (forkMessage.getRole() != ChatRole.USER) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "재생성은 사용자 메시지 뒤에서만 분기할 수 있습니다.");
        }
        ChatBranch branch = createBranchAt(sessionId, forkMessage);
        ChatMessageResult assistant = chatMessages.sendMessage(
                userId, sessionId, branch.getBranchId(), ChatRole.ASSISTANT, reply);
        log.info("Regeneration branch created: sessionId={}, branchId={}, forkMessageId={}",
                sessionId, branch.getBranchId(), forkMessageId);
        return new RegenerationResult(branch, assistant);
    }

    @Override
    public List<ChatBranch> listBranches(UUID userId, UUID sessionId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        return chatBranchRepository.findBySessionId(sessionId);
    }

    @Override
    @Transactional
    public void activateBranch(UUID userId, UUID sessionId, UUID branchId) {
        ChatSession session = getChatSessionUseCase.getSession(userId, sessionId);
        ChatBranch branch = chatBranchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "브랜치를 찾을 수 없습니다."));
        if (!branch.getSessionId().equals(sessionId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        chatSessionRepository.save(session.activateBranch(branchId, LocalDateTime.now()));
        log.info("Active branch changed: sessionId={}, branchId={}", sessionId, branchId);
    }

    private ChatMessage loadForkMessage(UUID userId, UUID sessionId, UUID forkMessageId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        ChatMessage forkMessage = chatMessageRepository.findById(forkMessageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다."));
        if (!forkMessage.getSessionId().equals(sessionId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        // 사이드 스레드·임시 채팅 메시지는 브랜치의 분기점이 될 수 없다
        if (forkMessage.getSideThreadId() != null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "사이드 스레드 메시지에서는 브랜치를 만들 수 없습니다.");
        }
        return forkMessage;
    }

    // 세션 행을 잠가서 개수 검사와 생성을 직렬화한다. 잠금 없이 세면 동시 요청으로 한도를 넘을 수 있다.
    private ChatBranch createBranchAt(UUID sessionId, ChatMessage forkMessage) {
        chatSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "상담 세션을 찾을 수 없습니다."));
        CounselingLimits.requireBelowLimit(
                chatBranchRepository.countBySessionId(sessionId), CounselingLimits.MAX_BRANCHES_PER_SESSION, "세션당 브랜치");

        ChatBranch branch = ChatBranch.builder()
                .branchId(UUID.randomUUID())
                .sessionId(sessionId)
                .parentBranchId(forkMessage.getBranchId())
                .forkMessageId(forkMessage.getMessageId())
                .createdAt(LocalDateTime.now())
                .build();
        ChatBranch saved = chatBranchRepository.save(branch);
        log.info("Chat branch created: sessionId={}, branchId={}, forkMessageId={}",
                sessionId, saved.getBranchId(), forkMessage.getMessageId());
        return saved;
    }
}
