package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.domain.ChatRole;

import java.util.List;
import java.util.UUID;

public interface SendChatMessageUseCase {

    ChatMessageResult sendMessage(UUID userId, UUID sessionId, UUID branchId, ChatRole role, String content);

    /** 메시지 수정: 새 revision을 만들고 활성 revision을 바꾼다. 원문 revision은 보존된다. */
    ChatMessageResult reviseMessage(UUID userId, UUID sessionId, UUID messageId, String newContent);

    /** 브랜치의 대화 경로(분기 지점까지의 부모 기록 + 이 브랜치의 메시지, 사이드 스레드 메시지 제외)를 조회한다. */
    List<ChatMessageResult> listBranchMessages(UUID userId, UUID sessionId, UUID branchId);

    /** 브랜치 안의 사이드 스레드(또는 임시 채팅 저장분)에 메시지를 추가한다. */
    ChatMessageResult saveToThread(UUID userId, UUID sessionId, UUID branchId, UUID sideThreadId,
                                   ChatRole role, String content);

    /** 사이드 스레드의 메시지만 시간순으로 조회한다. 브랜치 경로는 포함하지 않는다. */
    List<ChatMessageResult> listThreadMessages(UUID userId, UUID sessionId, UUID sideThreadId);

    /** 세션의 메시지 한 개를 조회한다. 소유하지 않은 세션이거나 다른 세션의 메시지면 찾을 수 없음으로 답한다. */
    ChatMessageResult getMessage(UUID userId, UUID sessionId, UUID messageId);

    /** 브랜치 경로 중 anchor 메시지까지를 문맥으로 조회한다. */
    List<ChatMessageResult> listContextUntil(UUID userId, UUID sessionId, UUID branchId, UUID anchorMessageId);
}
