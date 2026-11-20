package com.example.metame_backend.domain.diary.support;

import com.example.metame_backend.domain.diary.application.port.out.MetacogBettingRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogBetting;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeMetacogBettingRepository implements MetacogBettingRepositoryPort {

    private final Map<UUID, MetacogBetting> store = new LinkedHashMap<>();

    @Override
    public MetacogBetting save(MetacogBetting betting) {
        UUID id = betting.getBettingId() != null ? betting.getBettingId() : UUID.randomUUID();
        MetacogBetting saved = MetacogBetting.builder()
                .bettingId(id)
                .triggerId(betting.getTriggerId())
                .userId(betting.getUserId())
                .bettingCoin(betting.getBettingCoin())
                .errorMargin(betting.getErrorMargin())
                .isBankrupt(betting.getIsBankrupt())
                .rewardCoin(betting.getRewardCoin())
                .createdAt(betting.getCreatedAt() != null ? betting.getCreatedAt() : LocalDateTime.now())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<MetacogBetting> findById(UUID bettingId) {
        return Optional.ofNullable(store.get(bettingId));
    }

    @Override
    public Optional<MetacogBetting> findByIdForUpdate(UUID bettingId) {
        return findById(bettingId);
    }

    @Override
    public boolean existsByTriggerId(UUID triggerId) {
        return store.values().stream()
                .anyMatch(betting -> betting.getTriggerId().equals(triggerId));
    }
}
