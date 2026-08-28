package com.example.metame_backend.domain.metacognition.application.port.out;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface MetacognitionTagRepositoryPort {

    void deleteBySourceTypeAndSourceId(MetacognitionSourceType sourceType, UUID sourceId);

    void saveAll(UUID userId, UUID recordId, MetacognitionSourceType sourceType, UUID sourceId, List<MetacognitionTag> tags);

    List<MetacognitionTag> findBySourceTypeAndSourceIdOrderByLensAsc(MetacognitionSourceType sourceType, UUID sourceId);

    List<MetacognitionTag> findByUserIdAndRecordCreatedAtBetween(UUID userId, LocalDateTime startAt, LocalDateTime endAt);
}
