package com.example.metame_backend.domain.counseling.application.port.in;

import com.example.metame_backend.domain.counseling.application.port.in.GenerateCounselingReplyUseCase.ReplyStatus;
import com.example.metame_backend.domain.counseling.domain.TempChatThread;

import java.util.UUID;

public interface TempChatUseCase {

    /** 브랜치의 anchor 메시지 옆에서 임시 채팅을 시작한다. 장기 기억에는 쓰지 않는다(읽기만 한다). */
    TempChatThread start(UUID userId, UUID sessionId, UUID branchId, UUID anchorMessageId);

    TempChatThread get(UUID userId, UUID sessionId, UUID tempChatId);

    TempChatReply sendUserMessage(UUID userId, UUID sessionId, UUID tempChatId, String content);

    /** 버리기: 임시 채팅을 아무 것도 남기지 않고 삭제한다. */
    void discard(UUID userId, UUID sessionId, UUID tempChatId);

    /** 저장: SIDE_THREAD는 원래 브랜치에 사이드 스레드로, NEW_BRANCH는 anchor에서 분기한 새 브랜치로 옮긴다. */
    TempChatSaveResult save(UUID userId, UUID sessionId, UUID tempChatId, TempChatSaveMode mode);

    enum TempChatSaveMode { SIDE_THREAD, NEW_BRANCH }

    record TempChatReply(TempChatThread.Turn userTurn, TempChatThread.Turn assistantTurn, ReplyStatus replyStatus) {}

    record TempChatSaveResult(TempChatSaveMode mode, UUID branchId, UUID sideThreadId) {}
}
