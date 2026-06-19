package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class FakeAccuracyLogRepository implements AccuracyLogRepositoryPort {

    private final List<AccuracyLogEntity> store = new ArrayList<>();

    @Override
    public Optional<AccuracyLogEntity> findTopByUserIdOrderByCreatedAtDesc(UUID userId) {
        // 마지막에 저장된 항목을 최신으로 취급 (테스트에서 삽입 순서 = 시간 순서)
        var matching = store.stream()
                .filter(l -> userId.equals(l.getUserId()))
                .toList();
        return matching.isEmpty() ? Optional.empty() : Optional.of(matching.get(matching.size() - 1));
    }

    @Override
    public List<AccuracyLogEntity> findByUserIdOrderByCreatedAtDesc(UUID userId) {
        List<AccuracyLogEntity> result = store.stream()
                .filter(l -> userId.equals(l.getUserId()))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        Collections.reverse(result);
        return result;
    }

    @Override
    public AccuracyLogEntity save(AccuracyLogEntity accuracyLog) {
        if (accuracyLog.getLogId() == null) {
            ReflectionTestUtils.setField(accuracyLog, "logId", UUID.randomUUID());
        }
        store.add(accuracyLog);
        return accuracyLog;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        store.removeIf(l -> userId.equals(l.getUserId()));
    }
}
