package com.example.metame_backend.domain.counseling.domain.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.UUID;

/** MESSAGE_PERSISTED 이벤트의 내용. 배치 소속을 정하는 데 필요한 값이다. */
public record MessagePersistedPayload(UUID sessionId, UUID branchId, UUID sideThreadId, LocalDateTime createdAt) {

    private static final ObjectMapper JSON = new ObjectMapper();

    public String toJson() {
        try {
            return JSON.writeValueAsString(new Stored(sessionId, branchId, sideThreadId, createdAt.toString()));
        } catch (Exception e) {
            throw new IllegalStateException("아웃박스 payload 직렬화 실패", e);
        }
    }

    public static MessagePersistedPayload fromJson(String json) {
        try {
            Stored stored = JSON.readValue(json, Stored.class);
            return new MessagePersistedPayload(stored.sessionId(), stored.branchId(), stored.sideThreadId(),
                    LocalDateTime.parse(stored.createdAt()));
        } catch (Exception e) {
            throw new IllegalStateException("아웃박스 payload 해석 실패: " + json, e);
        }
    }

    // 저장 형식: 날짜는 문자열로 둔다 (Jackson 2에 java.time 모듈이 없다)
    private record Stored(UUID sessionId, UUID branchId, UUID sideThreadId, String createdAt) {}
}
