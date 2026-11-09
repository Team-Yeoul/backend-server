package com.example.metame_backend.domain.counseling.infrastructure.repository;

import com.example.metame_backend.domain.counseling.application.port.out.CrisisLogPort;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisAction;
import com.example.metame_backend.domain.counseling.domain.crisis.CrisisStage;
import com.example.metame_backend.domain.counseling.infrastructure.entity.CounselingCrisisLogEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class CrisisLogRepositoryAdapter implements CrisisLogPort {

    private final CrisisLogJpa logs;

    @Override
    public void record(UUID userId, String keyword, CrisisStage stage, CrisisAction action) {
        logs.save(CounselingCrisisLogEntity.builder()
                .logId(UUID.randomUUID()).userId(userId).detectedKeyword(keyword)
                .filterStage(stage.name()).actionTaken(action.name()).createdAt(LocalDateTime.now()).build());
    }
}
