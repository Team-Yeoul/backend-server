package com.example.metame_backend.domain.diary.application.port.out;

import com.example.metame_backend.domain.diary.domain.MetacogTrigger;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MetacogTriggerRepositoryPort {

    MetacogTrigger save(MetacogTrigger trigger);

    Optional<MetacogTrigger> findById(UUID triggerId);

    List<MetacogTrigger> findByRecordId(UUID recordId);
}
