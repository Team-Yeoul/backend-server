package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.OutboxEventEntity;
import org.springframework.data.domain.PageRequest;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxEventJpa extends JpaRepository<OutboxEventEntity, UUID> {

    // 발행 대기이고 실패 확정이 아닌 이벤트를 발생 순서대로 잠근다.
    // SKIP LOCKED(-2): 다른 인스턴스가 이미 잡은 행은 건너뛴다. 호출은 트랜잭션 안에서 해야 잠금이 유지된다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select e from OutboxEventEntity e where e.publishedAt is null and e.failedAt is null "
            + "order by e.createdAt asc, e.eventId asc")
    List<OutboxEventEntity> lockUnpublishedInOrder(PageRequest page);
}
