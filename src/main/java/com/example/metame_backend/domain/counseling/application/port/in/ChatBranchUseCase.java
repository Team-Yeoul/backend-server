package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.ChatBranch;

import java.util.List;
import java.util.UUID;

public interface ChatBranchUseCase {

    /** 사용자가 지정한 메시지 시점에서 새 브랜치를 만든다. 메시지 수정은 브랜치를 만들지 않는다. */
    ChatBranch createBranch(UUID userId, UUID sessionId, UUID forkMessageId);

    /**
     * AI 응답 재생성: forkMessageId(재생성 대상 응답 직전의 USER 메시지)에서 분기한 새 브랜치를 만들고,
     * 새 AI 응답을 그 브랜치의 첫 메시지로 저장한다. 활성 브랜치는 바꾸지 않는다.
     */
    RegenerationResult createRegenerationBranch(UUID userId, UUID sessionId, UUID forkMessageId, String reply);

    List<ChatBranch> listBranches(UUID userId, UUID sessionId);

    /** 세션의 활성 브랜치를 바꾼다. */
    void activateBranch(UUID userId, UUID sessionId, UUID branchId);

    record RegenerationResult(ChatBranch branch, ChatMessageResult assistantMessage) {}
}
