package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.infrastructure.entity.MoodRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface JpaMoodRecordRepository extends JpaRepository<MoodRecordEntity, MoodRecordEntity.Key> {

    List<MoodRecordEntity> findAllByIdUserIdAndIdMoodDateBetweenOrderByIdMoodDateAsc(UUID userId, LocalDate from, LocalDate to);
}
