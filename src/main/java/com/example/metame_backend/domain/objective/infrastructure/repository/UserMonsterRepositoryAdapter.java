package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.application.port.out.UserMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.UserMonster;
import com.example.metame_backend.domain.objective.infrastructure.entity.UserMirrorMonsterEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class UserMonsterRepositoryAdapter implements UserMonsterRepositoryPort {

    private final UserMirrorMonsterJpaRepository userMirrorMonsterJpaRepository;

    @Override
    public Optional<UserMonster> findByUserIdAndMonsterId(UUID userId, UUID monsterId) {
        return userMirrorMonsterJpaRepository.findByUserIdAndMonsterId(userId, monsterId)
                .map(UserMirrorMonsterEntity::toDomain);
    }

    @Override
    public UserMonster save(UserMonster userMonster) {
        return userMirrorMonsterJpaRepository.save(UserMirrorMonsterEntity.fromDomain(userMonster)).toDomain();
    }

    @Override
    public List<UserMonster> findAllByUserId(UUID userId, MonsterCategory category) {
        String categoryName = category == null ? null : category.name();
        return userMirrorMonsterJpaRepository.findAllByUserIdAndCategory(userId, categoryName).stream()
                .map(UserMirrorMonsterEntity::toDomain)
                .toList();
    }
}
