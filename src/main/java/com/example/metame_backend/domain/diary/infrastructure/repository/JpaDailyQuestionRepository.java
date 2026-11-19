package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface JpaDailyQuestionRepository extends JpaRepository<DailyQuestionEntity, UUID> {

    List<DailyQuestionEntity> findByRecordId(UUID recordId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from DailyQuestionEntity q where q.questionId = :questionId")
    java.util.Optional<DailyQuestionEntity> findForUpdate(@Param("questionId") UUID questionId);
}
