package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.infrastructure.entity.SensitiveDeletionScheduleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface JpaSensitiveDeletionScheduleRepository extends JpaRepository<SensitiveDeletionScheduleEntity, UUID> {

    @Query("SELECT s.userId FROM SensitiveDeletionScheduleEntity s WHERE s.executeAt <= :now")
    List<UUID> findUserIdsDueBefore(@Param("now") LocalDateTime now);
}
