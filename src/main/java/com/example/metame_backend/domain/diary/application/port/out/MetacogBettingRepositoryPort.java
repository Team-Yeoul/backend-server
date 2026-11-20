package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.MetacogBetting;

import java.util.Optional;
import java.util.UUID;

public interface MetacogBettingRepositoryPort {

    MetacogBetting save(MetacogBetting betting);

    Optional<MetacogBetting> findById(UUID bettingId);

    /** 같은 베팅에 대한 동시 정산을 직렬화하기 위해 행 잠금(PESSIMISTIC_WRITE)을 걸고 조회한다. 트랜잭션 안에서만 호출한다. */
    Optional<MetacogBetting> findByIdForUpdate(UUID bettingId);

    boolean existsByTriggerId(UUID triggerId);
}
