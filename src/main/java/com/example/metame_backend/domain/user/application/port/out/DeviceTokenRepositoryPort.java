package com.example.metame_backend.domain.user.application.port.out;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 기기 푸시 토큰 저장소. 토큰은 전체에서 하나이며, 다른 사용자가 등록하면 그 사용자 것으로 옮긴다. */
public interface DeviceTokenRepositoryPort {

    void upsert(UUID userId, String token, String platform, LocalDateTime now);

    List<String> findTokensByUserId(UUID userId);

    void deleteByToken(String token);

    void deleteByUserIdAndToken(UUID userId, String token);
}
