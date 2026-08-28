package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.domain.AccuracyLog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class FakeAccuracyLogRepository implements AccuracyLogRepositoryPort {

    private final List<AccuracyLog> store = new ArrayList<>();

    @Override
    public Optional<AccuracyLog> findTopByUserIdOrderByCreatedAtDesc(UUID userId) {
        // 마지막에 저장된 항목을 최신으로 취급 (테스트에서 삽입 순서 = 시간 순서)
        var matching = store.stream()
                .filter(l -> userId.equals(l.getUserId()))
                .toList();
        return matching.isEmpty() ? Optional.empty() : Optional.of(matching.get(matching.size() - 1));
    }

    @Override
    public List<AccuracyLog> findByUserIdOrderByCreatedAtDesc(UUID userId) {
        List<AccuracyLog> result = store.stream()
                .filter(l -> userId.equals(l.getUserId()))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        Collections.reverse(result);
        return result;
    }

    @Override
    public AccuracyLog save(AccuracyLog accuracyLog) {
        UUID id = accuracyLog.getLogId() != null ? accuracyLog.getLogId() : UUID.randomUUID();
        AccuracyLog saved = AccuracyLog.builder()
                .logId(id)
                .userId(accuracyLog.getUserId())
                .accuracyPercent(accuracyLog.getAccuracyPercent())
                .xpDelta(accuracyLog.getXpDelta())
                .maeDelta(accuracyLog.getMaeDelta())
                .scoreBasis(accuracyLog.getScoreBasis())
                .recordId(accuracyLog.getRecordId())
                .triggerId(accuracyLog.getTriggerId())
                .createdAt(accuracyLog.getCreatedAt())
                .build();
        store.add(saved);
        return saved;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.removeIf(l -> userId.equals(l.getUserId()));
    }
}
