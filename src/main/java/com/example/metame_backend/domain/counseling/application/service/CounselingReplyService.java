package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

// AI 호출(최대 30초)이 DB 커넥션을 붙잡지 않도록 이 서비스는 트랜잭션을 열지 않고,
// 메시지 저장/조회는 각각 트랜잭션을 가진 ChatMessageService에 위임한다
@Slf4j
@Service
@RequiredArgsConstructor
public class CounselingReplyService implements GenerateCounselingReplyUseCase {

    static final int MAX_RECALLED_MEMORIES = 3;

    private final SendChatMessageUseCase chatMessages;
    private final ChatBranchUseCase chatBranches;
    private final CounselingAIPort counselingAI;
    private final UserStylePort userStyles;
    private final MemoryRetrievalUseCase memories;

    @Override
    public ReplyResult sendUserMessage(UUID userId, UUID sessionId, UUID branchId, String content) {
        ChatMessageResult userMessage = chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.USER, content);
        try {
            return new ReplyResult(userMessage, replyToLatest(userId, sessionId, branchId), ReplyStatus.CREATED);
        } catch (RuntimeException e) {
            log.error("Counseling AI reply failed: sessionId={}, branchId={}", sessionId, branchId, e);
            return new ReplyResult(userMessage, null, ReplyStatus.FAILED);
        }
    }

    @Override
    public ChatMessageResult regenerateReply(UUID userId, UUID sessionId, UUID branchId, UUID assistantMessageId) {
        List<ChatMessageResult> history = chatMessages.listBranchMessages(userId, sessionId, branchId);
        int index = -1;
        for (int i = 0; i < history.size(); i++) {
            if (history.get(i).message().getMessageId().equals(assistantMessageId)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "메시지를 찾을 수 없습니다.");
        }
        boolean precededByUser = index > 0 && history.get(index - 1).message().getRole() == ChatRole.USER;
        if (history.get(index).message().getRole() != ChatRole.ASSISTANT || !precededByUser) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "재생성할 수 있는 AI 답변이 아닙니다.");
        }
        ChatMessageResult forkPoint = history.get(index - 1);

        // 재생성 문맥은 분기 지점(직전 USER 메시지)까지다. 이후 메시지는 이 답변의 근거가 아니다.
        List<CounselingAIPort.Turn> turns = history.subList(Math.max(0, index - CounselingLimits.MAX_HISTORY), index)
                .stream()
                .map(result -> new CounselingAIPort.Turn(result.message().getRole(), result.content()))
                .toList();
        // AI 호출이 실패하면 브랜치를 만들지 않는다. AI 호출은 트랜잭션 밖에서 한다.
        String reply = counselingAI.generateReply(turns, userStyles.styleOf(userId), recall(userId, turns));
        if (reply == null || reply.isBlank()) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 답변이 비어있습니다.");
        }
        return chatBranches.createRegenerationBranch(
                userId, sessionId, forkPoint.message().getMessageId(), reply.strip()).assistantMessage();
    }

    @Override
    public ChatMessageResult replyToLatest(UUID userId, UUID sessionId, UUID branchId) {
        List<ChatMessageResult> history = chatMessages.listBranchMessages(userId, sessionId, branchId);
        if (history.isEmpty() || history.get(history.size() - 1).message().getRole() != ChatRole.USER) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "답변할 사용자 메시지가 없습니다.");
        }

        List<CounselingAIPort.Turn> turns = history.subList(Math.max(0, history.size() - CounselingLimits.MAX_HISTORY), history.size())
                .stream()
                .map(result -> new CounselingAIPort.Turn(result.message().getRole(), result.content()))
                .toList();
        String reply = counselingAI.generateReply(turns, userStyles.styleOf(userId), recall(userId, turns));
        if (reply == null || reply.isBlank()) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 답변이 비어있습니다.");
        }
        return chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, reply.strip());
    }

    /**
     * 마지막 사용자 발화로 기억을 찾는다. 기억 조회 실패가 답변 실패로 번지지 않도록 빈 목록으로 대체한다.
     */
    private List<String> recall(UUID userId, List<CounselingAIPort.Turn> turns) {
        String query = turns.get(turns.size() - 1).content();
        try {
            return memories.retrieve(userId, query, MAX_RECALLED_MEMORIES).stream()
                    .map(MemoryRetrievalUseCase.RetrievedMemory::content)
                    .toList();
        } catch (RuntimeException e) {
            log.warn("Memory recall failed; replying without memories: userId={}", userId, e);
            return List.of();
        }
    }
}
