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

    // 발행 대기이고 실패 확정이 아닌 이벤트 중, 같은 스트림에서 자기보다 앞선 미발행 이벤트가 없는 것만 잠근다.
    // 즉 스트림마다 맨 앞 이벤트 하나만 잡을 수 있으므로, 여러 인스턴스가 같은 스트림을 동시에 처리하지 않는다.
    // 서로 다른 스트림은 동시에 잡을 수 있다. SKIP LOCKED(-2): 이미 잡힌 행은 건너뛴다.
    // 호출은 트랜잭션 안에서 해야 잠금이 유지된다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select e from OutboxEventEntity e where e.publishedAt is null and e.failedAt is null "
            + "and not exists (select p.eventId from OutboxEventEntity p where p.streamKey = e.streamKey "
            + "and p.publishedAt is null and p.failedAt is null "
            + "and (p.createdAt < e.createdAt or (p.createdAt = e.createdAt and p.eventId < e.eventId))) "
            + "order by e.createdAt asc, e.eventId asc")
    List<OutboxEventEntity> lockUnpublishedInOrder(PageRequest page);
}
