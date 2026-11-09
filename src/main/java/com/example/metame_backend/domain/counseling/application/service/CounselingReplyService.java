package com.example.metame_backend.domain.counseling.application.service;

import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.ChatMessageResult;
import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.MemoryRetrievalUseCase;
import com.example.metame_backend.domain.counseling.application.port.in.SendChatMessageUseCase;
import com.example.metame_backend.domain.counseling.application.port.out.CounselingAIPort;
import com.example.metame_backend.domain.counseling.application.port.out.CrisisLogPort;
import com.example.metame_backend.domain.counseling.domain.analysis.QueryType;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisDetector;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisResponses;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage;
import com.example.metame_backend.domain.counseling.application.port.out.ResponseTraceStorePort;
import com.example.metame_backend.domain.counseling.domain.trace.ResponseTrace;
import com.example.metame_backend.domain.counseling.application.port.out.UserStylePort;
import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.CounselingLimits;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// AI 호출(최대 30초)이 DB 커넥션을 붙잡지 않도록 이 서비스는 트랜잭션을 열지 않고,
// 메시지 저장/조회는 각각 트랜잭션을 가진 ChatMessageService에 위임한다
@Slf4j
@Service
public class CounselingReplyService implements GenerateCounselingReplyUseCase {

    private final SendChatMessageUseCase chatMessages;
    private final ChatBranchUseCase chatBranches;
    private final CounselingAIPort counselingAI;
    private final UserStylePort userStyles;
    private final MemoryRetrievalUseCase memories;
    private final ResponseTraceStorePort traces;
    private final CrisisLogPort crisisLogs;
    // 추적에 남길 모델 정보. 호출 기록(ai_model_runs)과 같은 설정을 읽는다.
    private final String provider;
    private final String modelId;

    static final String RETRIEVAL_POLICY_VERSION = "retrieval-v1";

    public CounselingReplyService(SendChatMessageUseCase chatMessages, ChatBranchUseCase chatBranches,
                                  CounselingAIPort counselingAI, UserStylePort userStyles,
                                  MemoryRetrievalUseCase memories, ResponseTraceStorePort traces,
                                  CrisisLogPort crisisLogs,
                                  @Value("${ai.provider:}") String provider,
                                  @Value("${ai.bedrock.model-id:}") String modelId) {
        this.chatMessages = chatMessages;
        this.chatBranches = chatBranches;
        this.counselingAI = counselingAI;
        this.userStyles = userStyles;
        this.memories = memories;
        this.traces = traces;
        this.crisisLogs = crisisLogs;
        this.provider = provider;
        this.modelId = modelId;
    }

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
        Answer answer = answer(userId, turns);
        ChatMessageResult assistant = chatBranches.createRegenerationBranch(
                userId, sessionId, forkPoint.message().getMessageId(), answer.reply()).assistantMessage();
        trace(assistant, answer);
        return assistant;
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
        Answer answer = answer(userId, turns);
        ChatMessageResult assistant = chatMessages.sendMessage(userId, sessionId, branchId, ChatRole.ASSISTANT, answer.reply());
        trace(assistant, answer);
        return assistant;
    }

    private record Answer(String reply, MemoryRetrievalUseCase.RetrievalResult recall, String route) {}

    // 질문 유형은 검색 한 번으로 정하고, 그 결과를 답변 프롬프트와 추적에 함께 쓴다
    // 위기 감지 (§83): 입력에서 감지하면 모델을 부르지 않고 안전 응답을 보낸다. 모델 답변에서 감지하면 버린다.
    private Answer answer(UUID userId, List<CounselingAIPort.Turn> turns) {
        String latestUserText = turns.get(turns.size() - 1).content();
        Optional<String> inputHit = CrisisDetector.detect(latestUserText);
        if (inputHit.isPresent()) {
            recordCrisis(userId, inputHit.get(), CrisisStage.INPUT, CrisisAction.SAFE_RESPONSE);
            return new Answer(CrisisResponses.SAFE_REPLY,
                    new MemoryRetrievalUseCase.RetrievalResult(QueryType.OPEN_CONVERSATION, List.of()), "crisis:input");
        }
        MemoryRetrievalUseCase.RetrievalResult recall = MemoryRecall.search(memories, userId, turns);
        List<String> recalled = recall.memories().stream()
                .map(MemoryRetrievalUseCase.RetrievedMemory::content)
                .toList();
        String reply = counselingAI.generateReply(turns, userStyles.styleOf(userId), recalled);
        if (reply == null || reply.isBlank()) {
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "AI 답변이 비어있습니다.");
        }
        Optional<String> outputHit = CrisisDetector.detect(reply);
        if (outputHit.isPresent()) {
            recordCrisis(userId, outputHit.get(), CrisisStage.OUTPUT, CrisisAction.AI_BLOCKED);
            return new Answer(CrisisResponses.SAFE_REPLY, recall, "crisis:output");
        }
        return new Answer(reply.strip(), recall, "memories:" + recall.memories().size());
    }

    // 위기 기록은 부가 기록이다. 저장이 실패해도 안전 응답은 보낸다.
    private void recordCrisis(UUID userId, String keyword, CrisisStage stage, CrisisAction action) {
        try {
            crisisLogs.record(userId, keyword, stage, action);
        } catch (RuntimeException e) {
            log.error("Crisis log save failed; safety reply still sent: stage={}", stage, e);
        }
    }

    // 추적은 부가 기록이다. 저장이 실패해도 답변은 돌려준다.
    private void trace(ChatMessageResult assistant, Answer answer) {
        try {
            traces.save(new ResponseTrace(assistant.message().getMessageId(), answer.recall().queryType(),
                    answer.route(), provider, modelId, RETRIEVAL_POLICY_VERSION));
        } catch (RuntimeException e) {
            log.warn("Response trace save failed, reply kept: messageId={}", assistant.message().getMessageId(), e);
        }
    }
}
