package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.ConsentRepositoryPort;
import com.example.metame_backend.domain.user.domain.ConsentType;
import com.example.metame_backend.domain.user.domain.UserConsent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeConsentRepository implements ConsentRepositoryPort {

    private final Map<String, UserConsent> current = new LinkedHashMap<>();
    private final List<UserConsent> history = new ArrayList<>();
    private java.time.LocalDateTime purgedBefore;

    @Override
    public List<UserConsent> findAllByUserId(UUID userId) {
        return current.values().stream().filter(c -> c.getUserId().equals(userId)).toList();
    }

    @Override
    public Optional<UserConsent> findByUserIdAndType(UUID userId, ConsentType type) {
        return Optional.ofNullable(current.get(key(userId, type)));
    }

    @Override
    public void save(UserConsent consent) {
        current.put(key(consent.getUserId(), consent.getType()), consent);
        history.add(consent);
    }

    @Override
    public int purgeWithdrawnBefore(java.time.LocalDateTime cutoff) {
        purgedBefore = cutoff;
        return 0;
    }

    /** 마지막 정리 호출의 기준 시각 (테스트 검증용). */
    public java.time.LocalDateTime purgedBefore() {
        return purgedBefore;
    }

    public List<UserConsent> history() {
        return List.copyOf(history);
    }

    private String key(UUID userId, ConsentType type) {
        return userId + ":" + type;
    }
}
