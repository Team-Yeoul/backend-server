package com.example.metame_backend.domain.counseling.application.port.in;

import java.util.UUID;

public interface GenerateCounselingReplyUseCase {

    /** USER 메시지를 저장한 뒤 AI 답변을 생성한다. AI 실패 시에도 USER 메시지는 저장된 상태로 남는다. */
    ReplyResult sendUserMessage(UUID userId, UUID sessionId, UUID branchId, String content);

    /** 브랜치의 마지막 USER 메시지에 대한 AI 답변을 (재)생성한다. 실패하면 예외를 던진다. */
    ChatMessageResult replyToLatest(UUID userId, UUID sessionId, UUID branchId);

    enum ReplyStatus { CREATED, FAILED }

    record ReplyResult(ChatMessageResult userMessage, ChatMessageResult assistantMessage, ReplyStatus replyStatus) {}
}
