package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import com.example.metame_backend.global.asset.AssetUrlResolver;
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
    private final AssetUrlResolver assetUrlResolver;

    @Override
    public Page<MirrorMonster> findAll(Pageable pageable) {
        return mirrorMonsterJpaRepository.findAll(pageable).map(this::toDomain);
    }

    @Override
    public List<MirrorMonster> findAll() {
        return mirrorMonsterJpaRepository.findAll().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Page<MirrorMonster> findAllWithIcon(Pageable pageable) {
        return mirrorMonsterJpaRepository.findAllWithIcon(pageable).map(this::toDomain);
    }

    @Override
    public List<MirrorMonster> findAllByConditionType(ConditionType conditionType) {
        return mirrorMonsterJpaRepository.findAllByConditionType(conditionType.name()).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Optional<MirrorMonster> findById(UUID monsterId) {
        return mirrorMonsterJpaRepository.findById(monsterId).map(this::toDomain);
    }

    /** DB에는 S3 키가 저장되어 있으므로, 조회 시점에 공개 URL로 바꿔서 도메인에 담는다. */
    private MirrorMonster toDomain(MirrorMonsterEntity entity) {
        MirrorMonster monster = entity.toDomain();
        return monster.toBuilder()
                .iconUrl(assetUrlResolver.resolve(monster.getIconUrl()))
                .build();
    }
}
