package com.example.metame_backend.domain.objective.support;

import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeMirrorMonsterRepository implements MirrorMonsterRepositoryPort {

    private final Map<UUID, MirrorMonster> store = new LinkedHashMap<>();

    public MirrorMonster save(MirrorMonster monster) {
        UUID id = monster.getMonsterId() != null ? monster.getMonsterId() : UUID.randomUUID();
        MirrorMonster saved = MirrorMonster.builder()
                .monsterId(id)
                .monsterCode(monster.getMonsterCode())
                .stageTitles(monster.getStageTitles())
                .monsterDescription(monster.getMonsterDescription())
                .category(monster.getCategory())
                .awarenessLevel(monster.getAwarenessLevel())
                .activeness(monster.getActiveness())
                .universality(monster.getUniversality())
                .maturity(monster.getMaturity())
                .baseRarityScore(monster.getBaseRarityScore())
                .baseRarity(monster.getBaseRarity())
                .conditionType(monster.getConditionType())
                .conditionValue(monster.getConditionValue())
                .iconUrl(monster.getIconUrl())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Page<MirrorMonster> findAll(Pageable pageable) {
        List<MirrorMonster> all = new ArrayList<>(store.values());
        int from = Math.min((int) pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    @Override
    public Page<MirrorMonster> findAllWithIcon(Pageable pageable) {
        List<MirrorMonster> all = store.values().stream().filter(MirrorMonster::hasIcon).toList();
        int from = Math.min((int) pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    @Override
    public List<MirrorMonster> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public List<MirrorMonster> findAllByConditionType(ConditionType conditionType) {
        return store.values().stream()
                .filter(monster -> monster.getConditionType() == conditionType)
                .toList();
    }

    @Override
    public Optional<MirrorMonster> findById(UUID monsterId) {
        return Optional.ofNullable(store.get(monsterId));
    }
}
