package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyResult;
import com.example.metame_backend.domain.counseling.domain.ChatSideThread;

import java.util.List;
import java.util.UUID;

public interface ChatSideThreadUseCase {

    /** 브랜치 안의 메시지를 기준으로 사이드 스레드를 만든다. 브랜치는 만들지 않는다. */
    ChatSideThread createSideThread(UUID userId, UUID sessionId, UUID branchId, UUID anchorMessageId);

    List<ChatMessageResult> listMessages(UUID userId, UUID sessionId, UUID sideThreadId);

    /** 사이드 스레드에 사용자 메시지를 남기고 AI 답변을 생성한다. 문맥은 anchor까지의 브랜치 경로 + 스레드 메시지다. */
    ReplyResult sendUserMessage(UUID userId, UUID sessionId, UUID sideThreadId, String content);
}
