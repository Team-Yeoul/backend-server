package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MirrorMonsterJpaRepository extends JpaRepository<MirrorMonsterEntity, UUID> {

    List<MirrorMonsterEntity> findAllByConditionType(String conditionType);
}
