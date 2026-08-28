package com.example.metame_backend.domain.diary.support;

import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;

import java.time.LocalDateTime;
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
                .createdAt(trigger.getCreatedAt() != null ? trigger.getCreatedAt() : LocalDateTime.now())
                .build();
        store.put(id, saved);
        return saved;
    }

    @Override
    public Optional<MetacogTrigger> findById(UUID triggerId) {
        return Optional.ofNullable(store.get(triggerId));
    }

    @Override
    public List<MetacogTrigger> findByRecordId(UUID recordId) {
        return store.values().stream()
                .filter(t -> t.getRecordId().equals(recordId))
                .toList();
    }
}
