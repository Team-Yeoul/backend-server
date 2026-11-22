package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.DeviceTokenRepositoryPort;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FakeDeviceTokenRepository implements DeviceTokenRepositoryPort {

    /** token -> userId */
    private final Map<String, UUID> tokens = new LinkedHashMap<>();

    @Override
    public void upsert(UUID userId, String token, String platform, LocalDateTime now) {
        tokens.put(token, userId);
    }

    @Override
    public List<String> findTokensByUserId(UUID userId) {
        return tokens.entrySet().stream().filter(e -> e.getValue().equals(userId)).map(Map.Entry::getKey).toList();
    }

    @Override
    public void deleteByToken(String token) {
        tokens.remove(token);
    }

    @Override
    public void deleteByUserIdAndToken(UUID userId, String token) {
        tokens.remove(token, userId);
    }
}
