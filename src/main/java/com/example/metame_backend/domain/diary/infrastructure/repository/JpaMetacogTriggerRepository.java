package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JpaMetacogTriggerRepository extends JpaRepository<MetacogTriggerEntity, UUID> {

    List<MetacogTriggerEntity> findByRecordId(UUID recordId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<MetacogTriggerEntity> findByTriggerId(UUID triggerId);

    @Query("select t from MetacogTriggerEntity t where t.userId = :userId and t.status = :status "
            + "and t.createdAt >= :from and t.createdAt < :to order by t.createdAt asc, t.triggerId asc")
    List<MetacogTriggerEntity> findInPeriod(@Param("userId") UUID userId,
                                            @Param("status") TriggerStatus status,
                                            @Param("from") LocalDateTime from,
                                            @Param("to") LocalDateTime to);
}
