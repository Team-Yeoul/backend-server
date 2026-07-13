package com.example.metame_backend.domain.metacognition.application.service;

import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionAIPort;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionScorer;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import com.example.metame_backend.domain.metacognition.infrastructure.entity.MetacognitionTagEntity;
import com.example.metame_backend.domain.metacognition.infrastructure.repository.MetacognitionTagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MetacognitionAnalysisService {

    private final MetacognitionAIPort metacognitionAIPort;
    private final MetacognitionTagRepository tagRepository;

    @Transactional
    public MetacognitionSummary analyzeAndSave(
            UUID userId,
            UUID recordId,
            MetacognitionSourceType sourceType,
            UUID sourceId,
            String text
    ) {
        tagRepository.deleteBySourceTypeAndSourceId(sourceType, sourceId);
        List<MetacognitionTag> tags = metacognitionAIPort.analyze(text);
        List<MetacognitionTagEntity> entities = tags.stream()
                .map(tag -> MetacognitionTagEntity.fromDomain(userId, recordId, sourceType, sourceId, tag))
                .toList();
        tagRepository.saveAll(entities);
        return MetacognitionScorer.summarize(tags);
    }

    public MetacognitionSummary getSourceSummary(MetacognitionSourceType sourceType, UUID sourceId) {
        List<MetacognitionTag> tags = tagRepository.findBySourceTypeAndSourceIdOrderByLensAsc(sourceType, sourceId)
                .stream()
                .map(MetacognitionTagEntity::toDomain)
                .toList();
        return MetacognitionScorer.summarize(tags);
    }

    public MetacognitionSummary getUserSummary(UUID userId, LocalDate startDate, LocalDate endDate) {
        LocalDate effectiveStart = startDate != null ? startDate : LocalDate.of(2000, 1, 1);
        LocalDate effectiveEnd = endDate != null ? endDate : LocalDate.now();
        List<MetacognitionTag> tags = tagRepository.findByUserIdAndRecordCreatedAtBetween(
                        userId,
                        effectiveStart.atStartOfDay(),
                        effectiveEnd.atTime(LocalTime.MAX)
                )
                .stream()
                .map(MetacognitionTagEntity::toDomain)
                .toList();
        return MetacognitionScorer.summarize(tags);
    }
}
