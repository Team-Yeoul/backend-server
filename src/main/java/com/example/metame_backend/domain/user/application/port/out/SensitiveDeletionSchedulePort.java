package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.SensitiveDeletionSchedule;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 민감정보 예약 삭제 저장소 아웃바운드 포트. */
public interface SensitiveDeletionSchedulePort {

    Optional<SensitiveDeletionSchedule> findByUserId(UUID userId);

    void save(SensitiveDeletionSchedule schedule);

    void deleteByUserId(UUID userId);

    /** 실행 시각이 now 이전이거나 같은 예약의 사용자 ID. */
    List<UUID> findUserIdsDueBefore(LocalDateTime now);
}
