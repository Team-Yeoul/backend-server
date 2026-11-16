package com.example.metame_backend.domain.objective.application.port.out;

import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.UserMonster;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserMonsterRepositoryPort {

    /**
     * 캡처(개수 증가) 직전에 읽는다. 동시 요청이 같은 개수를 덮어쓰지 않도록 그 행을 잠그므로 트랜잭션 안에서 호출해야 한다.
     */
    Optional<UserMonster> findByUserIdAndMonsterId(UUID userId, UUID monsterId);

    UserMonster save(UserMonster userMonster);

    /**
     * 도감 마스터 데이터 규모가 작아(최대 수백 종) DB 페이지네이션 대신 전체를 가져와
     * 서비스 계층(rarity/최신순 정렬 등)에서 처리한다. category가 null이면 전체 조회.
     */
    List<UserMonster> findAllByUserId(UUID userId, MonsterCategory category);
}
