package com.example.metame_backend.domain.counseling.application.port.in;

import java.util.UUID;

public interface GenerateCounselingReplyUseCase {

    /** USER 메시지를 저장한 뒤 AI 답변을 생성한다. AI 실패 시에도 USER 메시지는 저장된 상태로 남는다. */
    ReplyResult sendUserMessage(UUID userId, UUID sessionId, UUID branchId, String content);

    /** 브랜치의 마지막 USER 메시지에 대한 AI 답변을 (재)생성한다. 실패하면 예외를 던진다. */
    ChatMessageResult replyToLatest(UUID userId, UUID sessionId, UUID branchId);

    /**
     * AI 응답을 재생성해 같은 Assistant 메시지의 새 Generation으로 저장하고 선택한다.
     * 메시지 수정이나 재생성은 브랜치를 만들지 않는다. 현재 브랜치의 메시지만 재생성할 수 있다.
     */
    ChatMessageResult regenerateReply(UUID userId, UUID sessionId, UUID branchId, UUID assistantMessageId);

    enum ReplyStatus { CREATED, FAILED }

    record ReplyResult(ChatMessageResult userMessage, ChatMessageResult assistantMessage, ReplyStatus replyStatus) {}
}
