package com.example.metame_backend.domain.diary.infrastructure.repository;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class DailyRecordRepositoryAdapter implements DailyRecordRepositoryPort {

    private final JpaDailyRecordRepository jpaDailyRecordRepository;

    @Override
    public DailyRecord save(DailyRecord record) {
        return jpaDailyRecordRepository.save(DailyRecordEntity.fromDomain(record)).toDomain();
    }

    @Override
    public Optional<DailyRecord> findById(UUID recordId) {
        return jpaDailyRecordRepository.findById(recordId).map(DailyRecordEntity::toDomain);
    }

    @Override
    public boolean existsByUserIdAndCreatedAtDate(UUID userId, LocalDate date) {
        return jpaDailyRecordRepository.existsByUserIdAndCreatedAtDate(userId, date);
    }

    @Override
    public Page<DailyRecord> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable) {
        return jpaDailyRecordRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(DailyRecordEntity::toDomain);
    }

    @Override
    public Page<DailyRecord> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable) {
        return jpaDailyRecordRepository
                .findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, startAt, endAt, pageable)
                .map(DailyRecordEntity::toDomain);
    }

    @Override
    public void delete(DailyRecord record) {
        jpaDailyRecordRepository.deleteById(record.getRecordId());
    }
}
