package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JpaDailyQuestionRepository extends JpaRepository<DailyQuestionEntity, UUID> {

    List<DailyQuestionEntity> findByRecordId(UUID recordId);
}
