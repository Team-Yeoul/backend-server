package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.TempChatThread;

import java.util.Optional;
import java.util.UUID;

/** 임시 채팅 저장소. 만료(TTL)는 구현체가 관리한다. */
public interface TempChatStorePort {
    void save(TempChatThread thread);
    Optional<TempChatThread> find(UUID tempChatId);
    void delete(UUID tempChatId);

    /** 사용자의 살아 있는(TTL 안의) 임시 채팅 수. */
    int countActiveByUser(UUID userId);

    /** 이름 단위 잠금(임시 채팅 ID 또는 사용자 ID). 얻지 못하면 false (다른 요청이 처리 중). */
    boolean tryLock(String lockName);

    void unlock(String lockName);
}
