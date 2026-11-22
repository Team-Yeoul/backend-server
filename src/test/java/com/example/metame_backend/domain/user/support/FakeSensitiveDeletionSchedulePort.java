package com.example.metame_backend.domain.user.support;

import com.example.metame_backend.domain.user.application.port.out.SensitiveDeletionSchedulePort;
import com.example.metame_backend.domain.user.domain.SensitiveDeletionSchedule;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeSensitiveDeletionSchedulePort implements SensitiveDeletionSchedulePort {

    private final Map<UUID, SensitiveDeletionSchedule> schedules = new LinkedHashMap<>();

    @Override
    public Optional<SensitiveDeletionSchedule> findByUserId(UUID userId) {
        return Optional.ofNullable(schedules.get(userId));
    }

    @Override
    public void save(SensitiveDeletionSchedule schedule) {
        schedules.put(schedule.userId(), schedule);
    }

    @Override
    public void deleteByUserId(UUID userId) {
        schedules.remove(userId);
    }

    @Override
    public List<UUID> findUserIdsDueBefore(LocalDateTime now) {
        return schedules.values().stream()
                .filter(s -> !s.executeAt().isAfter(now))
                .map(SensitiveDeletionSchedule::userId)
                .toList();
    }
}
