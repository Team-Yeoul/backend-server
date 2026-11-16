package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MetacogTriggerRepositoryPort {

    MetacogTrigger save(MetacogTrigger trigger);

    Optional<MetacogTrigger> findById(UUID triggerId);

    /** 같은 트리거에 대한 동시 결과 입력을 직렬화하기 위해 행 잠금(PESSIMISTIC_WRITE)을 걸고 조회한다. 트랜잭션 안에서만 호출한다. */
    Optional<MetacogTrigger> findByIdForUpdate(UUID triggerId);

    List<MetacogTrigger> findByRecordId(UUID recordId);

    /**
     * 사용자의 완료(COMPLETED) 트리거 중 생성 시각이 [fromInclusive, toExclusive) 인 것을
     * (생성 시각, 트리거 ID) 오름차순으로 반환한다. 정렬 타이브레이커가 있어 페이지 경계가 흔들리지 않는다.
     */
    List<MetacogTrigger> findCompletedByUserBetween(UUID userId, LocalDateTime fromInclusive, LocalDateTime toExclusive);
}
