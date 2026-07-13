package com.example.metame_backend.domain.metacognition.infrastructure.repository;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.infrastructure.entity.MetacognitionTagEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface MetacognitionTagRepository extends JpaRepository<MetacognitionTagEntity, UUID> {

    void deleteBySourceTypeAndSourceId(MetacognitionSourceType sourceType, UUID sourceId);

    List<MetacognitionTagEntity> findBySourceTypeAndSourceIdOrderByLensAsc(MetacognitionSourceType sourceType, UUID sourceId);

    List<MetacognitionTagEntity> findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(
            UUID userId,
            LocalDateTime startAt,
            LocalDateTime endAt
    );

    @Query("""
            SELECT tag
            FROM MetacognitionTagEntity tag
            JOIN DailyRecordEntity record ON record.recordId = tag.recordId
            WHERE tag.userId = :userId
              AND record.createdAt BETWEEN :startAt AND :endAt
            ORDER BY record.createdAt ASC, tag.lens ASC
            """)
    List<MetacognitionTagEntity> findByUserIdAndRecordCreatedAtBetween(
            @Param("userId") UUID userId,
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt
    );
}
