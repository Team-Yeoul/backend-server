package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.MoodRecordRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MoodRecord;
import com.example.metame_backend.domain.diary.infrastructure.entity.MoodRecordEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MoodRecordRepositoryAdapter implements MoodRecordRepositoryPort {

    private final JpaMoodRecordRepository jpaMoodRecordRepository;

    @Override
    public List<MoodRecord> findAllByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to) {
        return jpaMoodRecordRepository
                .findAllByIdUserIdAndIdMoodDateBetweenOrderByIdMoodDateAsc(userId, from, to)
                .stream()
                .map(MoodRecordEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void save(MoodRecord record) {
        jpaMoodRecordRepository.upsert(record.userId(), record.date(), record.mood().name(), record.updatedAt());
    }
}
