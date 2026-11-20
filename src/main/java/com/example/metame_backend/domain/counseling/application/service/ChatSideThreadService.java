package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.ChatSideThreadUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSideThreadRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.ChatSessionRepositoryPort;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// AI 호출이 DB 커넥션을 붙잡지 않도록 sendUserMessage는 트랜잭션을 열지 않는다. 저장은 ChatMessageService가 각각 처리한다.
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatSideThreadService implements ChatSideThreadUseCase {

    private final ChatSideThreadRepositoryPort sideThreadRepository;
    private final ChatSessionRepositoryPort chatSessionRepository;
    private final GetChatSessionUseCase getChatSessionUseCase;
    private final SendChatMessageUseCase chatMessages;
    private final CounselingAIPort counselingAI;
    private final UserStylePort userStyles;
    private final MemoryRetrievalUseCase memories;
    private final CrisisGate crisis;

    @Override
    @Transactional
    public ChatSideThread createSideThread(UUID userId, UUID sessionId, UUID branchId, UUID anchorMessageId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        // 세션 행을 잠가서 개수 검사와 생성을 직렬화한다
        chatSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "상담 세션을 찾을 수 없습니다."));
        // 브랜치 소유와 기준 메시지가 브랜치 경로에 있는지 검증한다
        chatMessages.listContextUntil(userId, sessionId, branchId, anchorMessageId);
        CounselingLimits.requireBelowLimit(sideThreadRepository.countByBranchId(branchId),
                CounselingLimits.MAX_SIDE_THREADS_PER_BRANCH, "브랜치당 사이드 스레드");

        ChatSideThread sideThread = ChatSideThread.builder()
                .sideThreadId(UUID.randomUUID())
                .sessionId(sessionId)
                .branchId(branchId)
                .anchorMessageId(anchorMessageId)
                .createdAt(LocalDateTime.now())
                .build();
        ChatSideThread saved = sideThreadRepository.save(sideThread);
        log.info("Side thread created: sessionId={}, branchId={}, sideThreadId={}", sessionId, branchId, saved.getSideThreadId());
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessageResult> listMessages(UUID userId, UUID sessionId, UUID sideThreadId) {
        findOwnedThread(userId, sessionId, sideThreadId);
        return chatMessages.listThreadMessages(userId, sessionId, sideThreadId);
    }

    @Override
    public ReplyResult sendUserMessage(UUID userId, UUID sessionId, UUID sideThreadId, String content) {
        ChatSideThread thread = findOwnedThread(userId, sessionId, sideThreadId);
        UUID branchId = thread.getBranchId();
        ChatMessageResult userMessage = chatMessages.saveToThread(
                userId, sessionId, branchId, sideThreadId, ChatRole.USER, content);
        try {
            // 위기 감지 (§83): 입력에서 감지하면 모델을 부르지 않고 안전 응답을 저장한다
            Optional<String> inputSafe = crisis.screenInput(userId, content);
            if (inputSafe.isPresent()) {
                ChatMessageResult safe = chatMessages.saveToThread(
                        userId, sessionId, branchId, sideThreadId, ChatRole.ASSISTANT, inputSafe.get());
                return new ReplyResult(userMessage, safe, ReplyStatus.CREATED);
            }
            List<ChatMessageResult> context = chatMessages.listContextUntil(
                    userId, sessionId, branchId, thread.getAnchorMessageId());
            List<ChatMessageResult> threadHistory = chatMessages.listThreadMessages(userId, sessionId, sideThreadId);

            List<ChatMessageResult> combined = new ArrayList<>(context);
            combined.addAll(threadHistory);
            var turns = toTurns(combined);
            String reply = counselingAI.generateReply(turns, userStyles.styleOf(userId),
                    MemoryRecall.forTurns(memories, userId, turns, sideThreadId));
            if (reply == null || reply.isBlank()) {
                throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 답변이 비어있습니다.");
            }
            // 위기 감지 (§83): 모델 답변에서 감지하면 그 답변을 버리고 안전 응답으로 바꾼다
            String finalReply = crisis.screenOutput(userId, reply.strip()).orElse(reply.strip());
            ChatMessageResult assistant = chatMessages.saveToThread(
                    userId, sessionId, branchId, sideThreadId, ChatRole.ASSISTANT, finalReply);
            return new ReplyResult(userMessage, assistant, ReplyStatus.CREATED);
        } catch (RuntimeException e) {
            log.error("Side thread AI reply failed: sessionId={}, sideThreadId={}", sessionId, sideThreadId, e);
            return new ReplyResult(userMessage, null, ReplyStatus.FAILED);
        }
    }

    private List<CounselingAIPort.Turn> toTurns(List<ChatMessageResult> history) {
        return history.subList(Math.max(0, history.size() - CounselingLimits.MAX_HISTORY), history.size()).stream()
                .map(result -> new CounselingAIPort.Turn(result.message().getRole(), result.content()))
                .toList();
    }

    private ChatSideThread findOwnedThread(UUID userId, UUID sessionId, UUID sideThreadId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        ChatSideThread thread = sideThreadRepository.findById(sideThreadId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "사이드 스레드를 찾을 수 없습니다."));
        if (!thread.getSessionId().equals(sessionId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return thread;
    }
}
