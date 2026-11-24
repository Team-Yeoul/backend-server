package com.example.metame_backend.domain.objective.application.port.out;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MirrorMonsterRepositoryPort {

    Page<MirrorMonster> findAll(Pageable pageable);

    List<MirrorMonster> findAll();

    /** 아이콘 이미지가 있는 몬스터만 페이지로 조회한다(도감 목록용). */
    Page<MirrorMonster> findAllWithIcon(Pageable pageable);

    List<MirrorMonster> findAllByConditionType(ConditionType conditionType);

    Optional<MirrorMonster> findById(UUID monsterId);
}
