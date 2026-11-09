package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.infrastructure.entity.OutboxEventEntity;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxEventJpa extends JpaRepository<OutboxEventEntity, UUID> {

    @Query("select e from OutboxEventEntity e where e.publishedAt is null order by e.createdAt asc, e.eventId asc")
    List<OutboxEventEntity> findUnpublishedInOrder(PageRequest page);
}
