package com.example.metame_backend.domain.metacognition.infrastructure.repository;

import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionTagRepositoryPort;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import com.example.metame_backend.domain.metacognition.infrastructure.entity.MetacognitionTagEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MetacognitionTagRepositoryAdapter implements MetacognitionTagRepositoryPort {

    private final MetacognitionTagJpaRepository metacognitionTagJpaRepository;

    @Override
    public void deleteBySourceTypeAndSourceId(MetacognitionSourceType sourceType, UUID sourceId) {
        metacognitionTagJpaRepository.deleteBySourceTypeAndSourceId(sourceType, sourceId);
    }

    @Override
    public void saveAll(UUID userId, UUID recordId, MetacognitionSourceType sourceType, UUID sourceId, List<MetacognitionTag> tags) {
        List<MetacognitionTagEntity> entities = tags.stream()
                .map(tag -> MetacognitionTagEntity.fromDomain(userId, recordId, sourceType, sourceId, tag))
                .toList();
        metacognitionTagJpaRepository.saveAll(entities);
    }

    @Override
    public List<MetacognitionTag> findBySourceTypeAndSourceIdOrderByLensAsc(MetacognitionSourceType sourceType, UUID sourceId) {
        return metacognitionTagJpaRepository.findBySourceTypeAndSourceIdOrderByLensAsc(sourceType, sourceId).stream()
                .map(MetacognitionTagEntity::toDomain)
                .toList();
    }

    @Override
    public List<MetacognitionTag> findByUserIdAndRecordCreatedAtBetween(UUID userId, LocalDateTime startAt, LocalDateTime endAt) {
        return metacognitionTagJpaRepository.findByUserIdAndRecordCreatedAtBetween(userId, startAt, endAt).stream()
                .map(MetacognitionTagEntity::toDomain)
                .toList();
    }
}
