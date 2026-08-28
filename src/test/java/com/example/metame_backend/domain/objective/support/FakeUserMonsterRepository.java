package com.example.metame_backend.domain.objective.support;

import com.example.metame_backend.domain.objective.application.port.out.UserMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.UserMonster;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeUserMonsterRepository implements UserMonsterRepositoryPort {

    private final Map<UUID, UserMonster> store = new LinkedHashMap<>();
    private final FakeMirrorMonsterRepository catalog;

    public FakeUserMonsterRepository(FakeMirrorMonsterRepository catalog) {
        this.catalog = catalog;
    }

    @Override
    public Optional<UserMonster> findByUserIdAndMonsterId(UUID userId, UUID monsterId) {
        return store.values().stream()
                .filter(userMonster -> userMonster.getUserId().equals(userId) && userMonster.getMonsterId().equals(monsterId))
                .findFirst();
    }

    @Override
    public UserMonster save(UserMonster userMonster) {
        UUID id = userMonster.getUserMonsterId() != null ? userMonster.getUserMonsterId() : UUID.randomUUID();
        UserMonster saved = UserMonster.builder()
                .userMonsterId(id)
                .userId(userMonster.getUserId())
                .monsterId(userMonster.getMonsterId())
                .monsterCount(userMonster.getMonsterCount())
                .titleStage(userMonster.getTitleStage())
                .effectiveRarity(userMonster.getEffectiveRarity())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public java.util.List<UserMonster> findAllByUserId(UUID userId, MonsterCategory category) {
        return store.values().stream()
                .filter(userMonster -> userMonster.getUserId().equals(userId))
                .filter(userMonster -> category == null
                        || catalog.findById(userMonster.getMonsterId())
                                .map(monster -> monster.getCategory() == category)
                                .orElse(false))
                .toList();
    }
}
