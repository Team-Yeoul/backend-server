package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.infrastructure.entity.MoodRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface JpaMoodRecordRepository extends JpaRepository<MoodRecordEntity, MoodRecordEntity.Key> {

    List<MoodRecordEntity> findAllByIdUserIdAndIdMoodDateBetweenOrderByIdMoodDateAsc(UUID userId, LocalDate from, LocalDate to);

    /** (user_id, mood_date)가 이미 있으면 덮어쓴다. 동시에 처음 쓰는 요청이 와도 한쪽이 실패하지 않는다. */
    @Modifying
    @Query(value = "INSERT INTO mood_records (user_id, mood_date, mood, updated_at) "
            + "VALUES (:userId, :moodDate, :mood, :updatedAt) "
            + "ON CONFLICT (user_id, mood_date) DO UPDATE SET mood = EXCLUDED.mood, updated_at = EXCLUDED.updated_at",
            nativeQuery = true)
    int upsert(@Param("userId") UUID userId, @Param("moodDate") LocalDate moodDate,
               @Param("mood") String mood, @Param("updatedAt") LocalDateTime updatedAt);
}
