package com.example.metame_backend.domain.diary.support;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class FakeDailyRecordRepository implements DailyRecordRepositoryPort {

    private final Map<UUID, DailyRecord> store = new LinkedHashMap<>();

    @Override
    public DailyRecord save(DailyRecord record) {
        UUID id = record.getRecordId() != null ? record.getRecordId() : UUID.randomUUID();
        LocalDateTime createdAt = record.getCreatedAt() != null ? record.getCreatedAt() : LocalDateTime.now();
        DailyRecord saved = DailyRecord.builder()
                .recordId(id)
                .userId(record.getUserId())
                .createdAt(createdAt)
                .recordedAt(record.getRecordedAt() != null ? record.getRecordedAt() : createdAt)
                .recordedDate(record.getRecordedDate() != null ? record.getRecordedDate() : createdAt.toLocalDate())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<DailyRecord> findById(UUID recordId) {
        return Optional.ofNullable(store.get(recordId));
    }

    @Override
    public boolean existsByUserIdAndCreatedAtDate(UUID userId, LocalDate date) {
        return store.values().stream()
                .anyMatch(record -> record.getUserId().equals(userId)
                        && record.getRecordDate() != null
                        && record.getRecordDate().equals(date));
    }

    @Override
    public Page<DailyRecord> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable) {
        List<DailyRecord> filtered = store.values().stream()
                .filter(record -> record.getUserId().equals(userId))
                .sorted(Comparator.comparing(DailyRecord::getCreatedAt).reversed())
                .collect(Collectors.toList());
        return new PageImpl<>(filtered, pageable, filtered.size());
    }

    @Override
    public Page<DailyRecord> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable) {
        List<DailyRecord> filtered = store.values().stream()
                .filter(record -> record.getUserId().equals(userId))
                .filter(record -> !record.getCreatedAt().isBefore(startAt) && !record.getCreatedAt().isAfter(endAt))
                .sorted(Comparator.comparing(DailyRecord::getCreatedAt).reversed())
                .collect(Collectors.toList());
        return new PageImpl<>(filtered, pageable, filtered.size());
    }

    @Override
    public void delete(DailyRecord record) {
        store.remove(record.getRecordId());
    }
}
