package com.example.metame_backend.domain.diary.support;

import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeMetacogTriggerRepository implements MetacogTriggerRepositoryPort {

    private final Map<UUID, MetacogTrigger> store = new LinkedHashMap<>();

    @Override
    public MetacogTrigger save(MetacogTrigger trigger) {
        UUID id = trigger.getTriggerId() != null ? trigger.getTriggerId() : UUID.randomUUID();
        MetacogTrigger saved = MetacogTrigger.builder()
                .triggerId(id)
                .userId(trigger.getUserId())
                .recordId(trigger.getRecordId())
                .domain(trigger.getDomain())
                .status(trigger.getStatus())
                .predictedScore(trigger.getPredictedScore())
                .predictedTimeMin(trigger.getPredictedTimeMin())
                .predictedSatisfaction(trigger.getPredictedSatisfaction())
                .actualScore(trigger.getActualScore())
                .actualTimeMin(trigger.getActualTimeMin())
                .actualSatisfaction(trigger.getActualSatisfaction())
                .maeScore(trigger.getMaeScore())
                .maeTime(trigger.getMaeTime())
                .maeSatisfaction(trigger.getMaeSatisfaction())
                .createdAt(trigger.getCreatedAt() != null ? trigger.getCreatedAt() : LocalDateTime.now(ZoneOffset.UTC))
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<MetacogTrigger> findById(UUID triggerId) {
        return Optional.ofNullable(store.get(triggerId));
    }

    @Override
    public Optional<MetacogTrigger> findByIdForUpdate(UUID triggerId) {
        return findById(triggerId);
    }

    @Override
    public List<MetacogTrigger> findByRecordId(UUID recordId) {
        return store.values().stream()
                .filter(t -> t.getRecordId().equals(recordId))
                .toList();
    }

    @Override
    public List<MetacogTrigger> findCompletedByUserBetween(UUID userId, LocalDateTime fromInclusive,
                                                           LocalDateTime toExclusive) {
        return store.values().stream()
                .filter(t -> t.getUserId().equals(userId) && t.getStatus() == TriggerStatus.COMPLETED)
                .filter(t -> !t.getCreatedAt().isBefore(fromInclusive) && t.getCreatedAt().isBefore(toExclusive))
                .sorted(Comparator.comparing(MetacogTrigger::getCreatedAt).thenComparing(MetacogTrigger::getTriggerId))
                .toList();
    }
}
