package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatSideThreadUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.application.port.in.GetChatSessionUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.TempChatUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.application.port.out.TempChatStorePort;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.domain.counseling.domain.TempChatThread;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

// 임시 채팅은 Redis에만 머문다. 저장은 DB 트랜잭션으로 묶고, 커밋이 끝난 뒤에 Redis 상태를 지운다.
// 같은 임시 채팅에 대한 쓰기는 잠금으로 직렬화하고, 사용자별 동시 생성 수도 잠금으로 제한한다.
@Slf4j
@Service
@RequiredArgsConstructor
public class TempChatService implements TempChatUseCase {

    private final TempChatStorePort store;
    private final GetChatSessionUseCase getChatSessionUseCase;
    private final SendChatMessageUseCase chatMessages;
    private final ChatBranchUseCase chatBranches;
    private final ChatSideThreadUseCase sideThreads;
    private final CounselingAIPort counselingAI;
    private final UserStylePort userStyles;
    private final MemoryRetrievalUseCase memories;
    private final CrisisGate crisis;
    private final TransactionTemplate transactionTemplate;

    @Override
    public TempChatThread start(UUID userId, UUID sessionId, UUID branchId, UUID anchorMessageId) {
        getChatSessionUseCase.getSession(userId, sessionId);
        return withLock("user:" + userId, () -> {
            // 브랜치 소유와 기준 메시지 검증
            chatMessages.listContextUntil(userId, sessionId, branchId, anchorMessageId);
            CounselingLimits.requireBelowLimit(store.countActiveByUser(userId),
                    CounselingLimits.MAX_ACTIVE_TEMP_CHATS_PER_USER, "사용자당 임시 채팅");

            TempChatThread thread = new TempChatThread(
                    UUID.randomUUID(), userId, sessionId, branchId, anchorMessageId, List.of(), LocalDateTime.now());
            store.save(thread);
            log.info("Temp chat started: sessionId={}, branchId={}, tempChatId={}", sessionId, branchId, thread.tempChatId());
            return thread;
        });
    }

    @Override
    public TempChatThread get(UUID userId, UUID sessionId, UUID tempChatId) {
        return loadOwned(userId, sessionId, tempChatId);
    }

    @Override
    public TempChatReply sendUserMessage(UUID userId, UUID sessionId, UUID tempChatId, String content) {
        CounselingLimits.requireValidContent(content);
        return withLock("temp:" + tempChatId, () -> {
            TempChatThread thread = loadOwned(userId, sessionId, tempChatId);
            // 한 번의 교환(USER + ASSISTANT)이 턴 한도를 넘으면 AI를 부르기 전에 거절한다
            CounselingLimits.requireBelowLimit(thread.turns().size() + 2 - 1,
                    CounselingLimits.MAX_TURNS_PER_TEMP_CHAT, "임시 채팅 턴");
            TempChatThread.Turn userTurn = new TempChatThread.Turn(ChatRole.USER, content);

            // 위기 감지 (§83): 입력에서 감지하면 모델을 부르지 않고 안전 응답을 턴으로 남긴다
            Optional<String> inputSafe = crisis.screenInput(userId, content);
            if (inputSafe.isPresent()) {
                TempChatThread.Turn safeTurn = new TempChatThread.Turn(ChatRole.ASSISTANT, inputSafe.get());
                store.save(thread.withTurns(List.of(userTurn, safeTurn)));
                return new TempChatReply(userTurn, safeTurn, ReplyStatus.CREATED);
            }

            // 문맥: 원래 브랜치의 anchor까지 + 임시 채팅 대화
            List<CounselingAIPort.Turn> history = new ArrayList<>();
            chatMessages.listContextUntil(userId, sessionId, thread.sourceBranchId(), thread.anchorMessageId())
                    .forEach(result -> history.add(new CounselingAIPort.Turn(result.message().getRole(), result.content())));
            thread.turns().forEach(turn -> history.add(new CounselingAIPort.Turn(turn.role(), turn.content())));
            history.add(new CounselingAIPort.Turn(ChatRole.USER, content));

            try {
                var turns = lastTurns(history);
                String reply = counselingAI.generateReply(turns, userStyles.styleOf(userId),
                        MemoryRecall.forTurns(memories, userId, turns));
                if (reply == null || reply.isBlank()) {
                    throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 답변이 비어있습니다.");
                }
                // 위기 감지 (§83): 모델 답변에서 감지하면 그 답변을 버리고 안전 응답으로 바꾼다
                String finalReply = crisis.screenOutput(userId, reply.strip()).orElse(reply.strip());
                TempChatThread.Turn assistantTurn = new TempChatThread.Turn(ChatRole.ASSISTANT, finalReply);
                store.save(thread.withTurns(List.of(userTurn, assistantTurn)));
                return new TempChatReply(userTurn, assistantTurn, ReplyStatus.CREATED);
            } catch (RuntimeException e) {
                log.error("Temp chat AI reply failed: sessionId={}, tempChatId={}", sessionId, tempChatId, e);
                // 사용자 메시지는 남겨서 재시도 시 내용을 잃지 않게 한다
                store.save(thread.withTurns(List.of(userTurn)));
                return new TempChatReply(userTurn, null, ReplyStatus.FAILED);
            }
        });
    }

    @Override
    public void discard(UUID userId, UUID sessionId, UUID tempChatId) {
        withLock("temp:" + tempChatId, () -> {
            loadOwned(userId, sessionId, tempChatId);
            store.delete(tempChatId);
            log.info("Temp chat discarded: sessionId={}, tempChatId={}", sessionId, tempChatId);
            return null;
        });
    }

    @Override
    public TempChatSaveResult save(UUID userId, UUID sessionId, UUID tempChatId, TempChatSaveMode mode) {
        return withLock("temp:" + tempChatId, () -> {
            TempChatThread thread = loadOwned(userId, sessionId, tempChatId);
            // DB 저장이 커밋된 뒤에만 Redis 상태를 지운다. 저장이 실패하면 예외가 나가고 임시 채팅은 그대로 남는다.
            TempChatSaveResult result = transactionTemplate.execute(status -> persist(thread, mode));
            store.delete(tempChatId);
            log.info("Temp chat saved: sessionId={}, tempChatId={}, mode={}", sessionId, tempChatId, mode);
            return result;
        });
    }

    private TempChatSaveResult persist(TempChatThread thread, TempChatSaveMode mode) {
        UUID userId = thread.userId();
        UUID sessionId = thread.sessionId();
        if (mode == TempChatSaveMode.SIDE_THREAD) {
            ChatSideThread sideThread = sideThreads.createSideThread(
                    userId, sessionId, thread.sourceBranchId(), thread.anchorMessageId());
            for (TempChatThread.Turn turn : thread.turns()) {
                chatMessages.saveToThread(userId, sessionId, thread.sourceBranchId(), sideThread.getSideThreadId(),
                        turn.role(), turn.content());
            }
            return new TempChatSaveResult(mode, thread.sourceBranchId(), sideThread.getSideThreadId());
        }

        // NEW_BRANCH: anchor 메시지에서 분기한 새 브랜치에 임시 대화를 일반 메시지로 남긴다
        ChatBranch branch = chatBranches.createBranch(userId, sessionId, thread.anchorMessageId());
        for (TempChatThread.Turn turn : thread.turns()) {
            chatMessages.sendMessage(userId, sessionId, branch.getBranchId(), turn.role(), turn.content());
        }
        return new TempChatSaveResult(mode, branch.getBranchId(), null);
    }

    private TempChatThread loadOwned(UUID userId, UUID sessionId, UUID tempChatId) {
        TempChatThread thread = store.find(tempChatId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "임시 채팅을 찾을 수 없거나 만료되었습니다."));
        if (!thread.userId().equals(userId) || !thread.sessionId().equals(sessionId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return thread;
    }

    private <T> T withLock(String lockName, Supplier<T> action) {
        if (!store.tryLock(lockName)) {
            throw new BusinessException(ErrorCode.COUNSELING_BUSY);
        }
        try {
            return action.get();
        } finally {
            store.unlock(lockName);
        }
    }

    private static List<CounselingAIPort.Turn> lastTurns(List<CounselingAIPort.Turn> history) {
        return history.subList(Math.max(0, history.size() - CounselingLimits.MAX_HISTORY), history.size());
    }
}
