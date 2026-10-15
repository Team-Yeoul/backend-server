package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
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

    private static final int MAX_HISTORY = 20;

    private final SendChatMessageUseCase chatMessages;
    private final CounselingAIPort counselingAI;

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
    public ChatMessageResult replyToLatest(UUID userId, UUID sessionId, UUID branchId) {
        List<ChatMessageResult> history = chatMessages.listBranchMessages(userId, sessionId, branchId);
        if (history.isEmpty() || history.get(history.size() - 1).message().getRole() != ChatRole.USER) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "답변할 사용자 메시지가 없습니다.");
        }

        List<CounselingAIPort.Turn> turns = history.subList(Math.max(0, history.size() - MAX_HISTORY), history.size())
                .stream()
                .map(result -> new CounselingAIPort.Turn(result.message().getRole(), result.content()))
                .toList();
        String reply = counselingAI.generateReply(turns);
        if (reply == null || reply.isBlank()) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 답변이 비어있습니다.");
        }
        return chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, reply.strip());
    }
}
