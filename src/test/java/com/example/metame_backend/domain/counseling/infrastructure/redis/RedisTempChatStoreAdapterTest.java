package com.example.metame_backend.domain.counseling.infrastructure.redis;

import com.example.metame_backend.domain.counseling.domain.ChatRole;
import com.example.metame_backend.domain.counseling.domain.TempChatThread;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 실제 Redis가 떠 있을 때만 실행된다(localhost:6379). Redis가 없으면 건너뛴다.
 * 임시 채팅 상태의 직렬화 왕복, TTL, 사용자별 인덱스, 이름 잠금의 계약을 실제 Redis로 검증한다.
 */
class RedisTempChatStoreAdapterTest {

    private static StringRedisTemplate redis;
    private static ObjectMapper mapper;
    private RedisTempChatStoreAdapter store;
    private final UUID userId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();

    @BeforeAll
    static void connect() {
        assumeTrue(isRedisReachable(), "Redis(localhost:6379)가 없어 건너뜀");
        LettuceConnectionFactory factory = new LettuceConnectionFactory("localhost", 6379);
        factory.afterPropertiesSet();
        redis = new StringRedisTemplate(factory);
        // 앱의 JacksonConfig와 같은 설정 (SNAKE_CASE + 모듈 등록)
        mapper = new ObjectMapper().findAndRegisterModules()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    }

    @AfterEach
    void cleanUp() {
        if (store != null) {
            // 이 테스트가 만든 사용자 인덱스만 지운다
            redis.delete("counseling:temp-chat-index:" + userId);
        }
    }

    private void init() {
        store = new RedisTempChatStoreAdapter(redis, mapper);
    }

    private TempChatThread thread() {
        return new TempChatThread(UUID.randomUUID(), userId, sessionId, UUID.randomUUID(), UUID.randomUUID(),
                List.of(new TempChatThread.Turn(ChatRole.USER, "질문 한글 🙂"),
                        new TempChatThread.Turn(ChatRole.ASSISTANT, "답변")),
                LocalDateTime.of(2026, 10, 20, 10, 0, 0));
    }

    @Test
    void roundTripKeepsEveryFieldIncludingKoreanAndEmoji() {
        init();
        TempChatThread original = thread();
        store.save(original);

        TempChatThread loaded = store.find(original.tempChatId()).orElseThrow();

        assertThat(loaded).isEqualTo(original);
    }

    @Test
    void savedThreadExpiresWithinTheTtl() {
        init();
        TempChatThread thread = thread();
        store.save(thread);

        Long ttl = redis.getExpire("counseling:temp-chat:" + thread.tempChatId());

        assertThat(ttl).isNotNull();
        assertThat(ttl).isPositive().isLessThanOrEqualTo(RedisTempChatStoreAdapter.TTL.toSeconds());
    }

    @Test
    void unknownIdIsEmpty() {
        init();
        assertThat(store.find(UUID.randomUUID())).isEmpty();
    }

    @Test
    void deleteRemovesThreadAndItsIndexEntry() {
        init();
        TempChatThread thread = thread();
        store.save(thread);
        assertThat(store.countActiveByUser(userId)).isEqualTo(1);

        store.delete(thread.tempChatId());

        assertThat(store.find(thread.tempChatId())).isEmpty();
        assertThat(store.countActiveByUser(userId)).isZero();
    }

    @Test
    void deleteOfUnknownIdIsHarmless() {
        init();
        store.delete(UUID.randomUUID());
        assertThat(store.countActiveByUser(userId)).isZero();
    }

    @Test
    void countTracksFiveThreadsAndStaleEntriesAreDropped() {
        init();
        TempChatThread first = thread();
        store.save(first);
        for (int i = 0; i < 4; i++) {
            store.save(thread());
        }
        assertThat(store.countActiveByUser(userId)).isEqualTo(5);

        // TTL 만료를 흉내: 실제 키만 지우고 인덱스는 그대로 둔다
        redis.delete("counseling:temp-chat:" + first.tempChatId());

        assertThat(store.countActiveByUser(userId)).isEqualTo(4);
        assertThat(redis.opsForSet().isMember("counseling:temp-chat-index:" + userId, first.tempChatId().toString())).isFalse();
    }

    @Test
    void countIsPerUser() {
        init();
        store.save(thread());
        UUID other = UUID.randomUUID();
        TempChatThread otherThread = new TempChatThread(UUID.randomUUID(), other, sessionId, UUID.randomUUID(),
                UUID.randomUUID(), List.of(), LocalDateTime.now());
        store.save(otherThread);

        assertThat(store.countActiveByUser(userId)).isEqualTo(1);
        assertThat(store.countActiveByUser(other)).isEqualTo(1);
        redis.delete("counseling:temp-chat-index:" + other);
        redis.delete("counseling:temp-chat:" + otherThread.tempChatId());
    }

    @Test
    void lockIsExclusiveUntilUnlocked() {
        init();
        String name = "temp:" + UUID.randomUUID();
        try {
            assertThat(store.tryLock(name)).isTrue();
            assertThat(store.tryLock(name)).isFalse();
            store.unlock(name);
            assertThat(store.tryLock(name)).isTrue();
        } finally {
            store.unlock(name);
        }
    }

    @Test
    void lockHasTtlSoACrashedHolderCannotBlockForever() {
        init();
        String name = "temp:" + UUID.randomUUID();
        try {
            assertThat(store.tryLock(name)).isTrue();
            Long ttl = redis.getExpire("counseling:temp-chat-lock:" + name);
            assertThat(ttl).isPositive().isLessThanOrEqualTo(RedisTempChatStoreAdapter.LOCK_TTL.toSeconds());
        } finally {
            store.unlock(name);
        }
    }

    @Test
    void unlockOfUnheldLockIsHarmless() {
        init();
        store.unlock("temp:" + UUID.randomUUID());
    }

    private static boolean isRedisReachable() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", 6379), 500);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
