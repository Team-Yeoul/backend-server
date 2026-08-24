package com.example.metame_backend.domain.objective.application.port.out;

import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.UserMonster;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserMonsterRepositoryPort {

    Optional<UserMonster> findByUserIdAndMonsterId(UUID userId, UUID monsterId);

    UserMonster save(UserMonster userMonster);

    /**
     * 도감 마스터 데이터 규모가 작아(최대 수백 종) DB 페이지네이션 대신 전체를 가져와
     * 서비스 계층(rarity/최신순 정렬 등)에서 처리한다. category가 null이면 전체 조회.
     */
    List<UserMonster> findAllByUserId(UUID userId, MonsterCategory category);
}
