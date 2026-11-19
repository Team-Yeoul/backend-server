package com.example.metame_backend.domain.metacognition.application.service;

import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionAIPort;
import com.example.metame_backend.domain.metacognition.application.port.out.MetacognitionTagRepositoryPort;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionScorer;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSourceType;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionSummary;
import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;
import com.example.metame_backend.global.common.KstTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MetacognitionAnalysisService {

    private final MetacognitionAIPort metacognitionAIPort;
    private final MetacognitionTagRepositoryPort tagRepository;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    /**
     * 텍스트를 AI로 분석해 태그를 만든다. 외부 AI 호출이므로 DB 트랜잭션 밖에서 호출한다.
     * 저장은 replaceTags에서 따로 한다. AI가 실패하면 기존 태그는 건드리지 않는다.
     * 클래스 수준의 읽기 전용 트랜잭션이 AI 호출 동안 열리지 않도록 NOT_SUPPORTED로 둔다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<MetacognitionTag> analyze(String text) {
        return metacognitionAIPort.analyze(text);
    }

    /**
     * 출처의 기존 태그를 지우고 새 태그로 교체한다. 짧은 트랜잭션에서 수행한다.
     * 부모 행 잠금: 호출부가 같은 트랜잭션에서 부모 행(질문/답변)을 먼저 UPDATE하여 행 잠금을 얻은 뒤 이 메서드를 호출한다.
     * 그러면 같은 답변에 대한 동시 갱신이 직렬화되고, 실패 시 트랜잭션이 롤백되어 기존 태그가 그대로 남는다.
     * 쓰기 작업이므로 읽기 전용 클래스 설정을 덮어써 읽기-쓰기 트랜잭션으로 참여한다.
     */
    @Transactional
    public MetacognitionSummary replaceTags(
            UUID userId,
            UUID recordId,
            MetacognitionSourceType sourceType,
            UUID sourceId,
            List<MetacognitionTag> tags
    ) {
        return transactionTemplate.execute(status -> {
            tagRepository.deleteBySourceTypeAndSourceId(sourceType, sourceId);
            tagRepository.saveAll(userId, recordId, sourceType, sourceId, tags);
            return MetacognitionScorer.summarize(tags);
        });
    }

    public MetacognitionSummary getSourceSummary(MetacognitionSourceType sourceType, UUID sourceId) {
        List<MetacognitionTag> tags = tagRepository.findBySourceTypeAndSourceIdOrderByLensAsc(sourceType, sourceId);
        return MetacognitionScorer.summarize(tags);
    }

    public MetacognitionSummary getUserSummary(UUID userId, LocalDate startDate, LocalDate endDate) {
        LocalDate effectiveStart = startDate != null ? startDate : LocalDate.of(2000, 1, 1);
        // 기본 종료일은 KST 기준 오늘이다. 서버 기본 시간대와 무관하게 같은 날짜를 얻는다.
        LocalDate effectiveEnd = endDate != null ? endDate : KstTime.today(clock);
        List<MetacognitionTag> tags = tagRepository.findByUserIdAndRecordCreatedAtBetween(
                userId,
                effectiveStart.atStartOfDay(),
                effectiveEnd.atTime(LocalTime.MAX)
        );
        return MetacognitionScorer.summarize(tags);
    }
}
