package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.SensitiveDeletionSchedulePort;
import com.example.metame_backend.domain.user.domain.SensitiveDeletionSchedule;
import com.example.metame_backend.domain.user.infrastructure.entity.SensitiveDeletionScheduleEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class SensitiveDeletionScheduleRepositoryAdapter implements SensitiveDeletionSchedulePort {

    private final JpaSensitiveDeletionScheduleRepository jpaRepository;

    @Override
    public Optional<SensitiveDeletionSchedule> findByUserId(UUID userId) {
        return jpaRepository.findById(userId).map(SensitiveDeletionScheduleEntity::toDomain);
    }

    @Override
    public void save(SensitiveDeletionSchedule schedule) {
        jpaRepository.save(SensitiveDeletionScheduleEntity.fromDomain(schedule));
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jpaRepository.deleteById(userId);
    }

    @Override
    public List<UUID> findUserIdsDueBefore(LocalDateTime now) {
        return jpaRepository.findUserIdsDueBefore(now);
    }
}
