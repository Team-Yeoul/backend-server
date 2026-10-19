package com.example.metame_backend.domain.counseling.infrastructure.redis;

import com.example.metame_backend.domain.counseling.application.port.out.TempChatStorePort;
import com.example.metame_backend.domain.counseling.domain.TempChatThread;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import com.example.metame_backend.domain.counseling.domain.ChatRole;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class RedisTempChatStoreAdapter implements TempChatStorePort {

    // 임시 채팅은 저장 또는 버리기 전까지 이 시간 뒤 사라진다
    static final Duration TTL = Duration.ofHours(24);
    // AI 호출(최대 30초)보다 길게 잡아서 호출 도중 잠금이 풀리지 않게 한다
    static final Duration LOCK_TTL = Duration.ofSeconds(60);

    private static final String KEY_PREFIX = "counseling:temp-chat:";
    private static final String INDEX_PREFIX = "counseling:temp-chat-index:";
    private static final String LOCK_PREFIX = "counseling:temp-chat-lock:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    /*
     * 저장 형식은 날짜를 문자열로 둔다. 앱의 ObjectMapper(Jackson 2)에는 java.time 모듈이 없어서
     * LocalDateTime을 직접 넣으면 직렬화가 실패한다(Spring Boot 4는 Jackson 3 기본).
     */
    record StoredThread(UUID tempChatId, UUID userId, UUID sessionId, UUID sourceBranchId, UUID anchorMessageId,
                        List<StoredTurn> turns, String createdAt) {}

    record StoredTurn(ChatRole role, String content) {}

    @Override
    public void save(TempChatThread thread) {
        try {
            redisTemplate.opsForValue().set(key(thread.tempChatId()), objectMapper.writeValueAsString(toStored(thread)), TTL);
        } catch (Exception e) {
            throw new IllegalStateException("임시 채팅 저장 실패", e);
        }
        // 사용자별 인덱스: 개수 제한 계산용. 인덱스 키도 TTL을 갖고, 만료된 항목은 countActiveByUser에서 걷어낸다.
        String indexKey = indexKey(thread.userId());
        redisTemplate.opsForSet().add(indexKey, thread.tempChatId().toString());
        redisTemplate.expire(indexKey, TTL);
    }

    @Override
    public Optional<TempChatThread> find(UUID tempChatId) {
        String json = redisTemplate.opsForValue().get(key(tempChatId));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(toDomain(objectMapper.readValue(json, StoredThread.class)));
        } catch (Exception e) {
            throw new IllegalStateException("임시 채팅 역직렬화 실패", e);
        }
    }

    @Override
    public void delete(UUID tempChatId) {
        find(tempChatId).ifPresent(thread ->
                redisTemplate.opsForSet().remove(indexKey(thread.userId()), tempChatId.toString()));
        redisTemplate.delete(key(tempChatId));
    }

    @Override
    public int countActiveByUser(UUID userId) {
        String indexKey = indexKey(userId);
        Set<String> ids = redisTemplate.opsForSet().members(indexKey);
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        int active = 0;
        for (String id : ids) {
            if (Boolean.TRUE.equals(redisTemplate.hasKey(KEY_PREFIX + id))) {
                active++;
            } else {
                redisTemplate.opsForSet().remove(indexKey, id);
            }
        }
        return active;
    }

    @Override
    public boolean tryLock(String lockName) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(LOCK_PREFIX + lockName, "1", LOCK_TTL));
    }

    @Override
    public void unlock(String lockName) {
        redisTemplate.delete(LOCK_PREFIX + lockName);
    }

    private static StoredThread toStored(TempChatThread thread) {
        List<StoredTurn> turns = thread.turns().stream()
                .map(turn -> new StoredTurn(turn.role(), turn.content()))
                .toList();
        return new StoredThread(thread.tempChatId(), thread.userId(), thread.sessionId(), thread.sourceBranchId(),
                thread.anchorMessageId(), turns, thread.createdAt().toString());
    }

    private static TempChatThread toDomain(StoredThread stored) {
        List<TempChatThread.Turn> turns = stored.turns().stream()
                .map(turn -> new TempChatThread.Turn(turn.role(), turn.content()))
                .toList();
        return new TempChatThread(stored.tempChatId(), stored.userId(), stored.sessionId(), stored.sourceBranchId(),
                stored.anchorMessageId(), turns, LocalDateTime.parse(stored.createdAt()));
    }

    private static String key(UUID tempChatId) {
        return KEY_PREFIX + tempChatId;
    }

    private static String indexKey(UUID userId) {
        return INDEX_PREFIX + userId;
    }
}
