package com.example.metame_backend.domain.objective.infrastructure.repository;

import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface MirrorMonsterJpaRepository extends JpaRepository<MirrorMonsterEntity, UUID> {

    List<MirrorMonsterEntity> findAllByConditionType(String conditionType);

    @Query("select m from MirrorMonsterEntity m where m.iconUrl is not null and trim(m.iconUrl) <> ''")
    Page<MirrorMonsterEntity> findAllWithIcon(Pageable pageable);
}
