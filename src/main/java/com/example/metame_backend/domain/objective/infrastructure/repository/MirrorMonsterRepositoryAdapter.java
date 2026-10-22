package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MirrorMonsterRepositoryAdapter implements MirrorMonsterRepositoryPort {

    private final MirrorMonsterJpaRepository mirrorMonsterJpaRepository;

    @Override
    public Page<MirrorMonster> findAll(Pageable pageable) {
        return mirrorMonsterJpaRepository.findAll(pageable).map(MirrorMonsterEntity::toDomain);
    }

    @Override
    public List<MirrorMonster> findAll() {
        return mirrorMonsterJpaRepository.findAll().stream()
                .map(MirrorMonsterEntity::toDomain)
                .toList();
    }

    @Override
    public List<MirrorMonster> findAllByConditionType(ConditionType conditionType) {
        return mirrorMonsterJpaRepository.findAllByConditionType(conditionType.name()).stream()
                .map(MirrorMonsterEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<MirrorMonster> findById(UUID monsterId) {
        return mirrorMonsterJpaRepository.findById(monsterId).map(MirrorMonsterEntity::toDomain);
    }
}
