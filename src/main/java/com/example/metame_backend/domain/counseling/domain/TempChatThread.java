package com.example.metame_backend.domain.counseling.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 임시 채팅 상태. DB가 아니라 Redis(TTL)에만 있으며, 저장을 선택하기 전까지 장기 기억에 반영되지 않는다.
 */
public record TempChatThread(
        UUID tempChatId,
        UUID userId,
        UUID sessionId,
        UUID sourceBranchId,
        UUID anchorMessageId,
        List<Turn> turns,
        LocalDateTime createdAt
) {

    public record Turn(ChatRole role, String content) {}

    public TempChatThread withTurns(List<Turn> additional) {
        List<Turn> merged = new ArrayList<>(turns);
        merged.addAll(additional);
        return new TempChatThread(tempChatId, userId, sessionId, sourceBranchId, anchorMessageId, merged, createdAt);
    }
}
