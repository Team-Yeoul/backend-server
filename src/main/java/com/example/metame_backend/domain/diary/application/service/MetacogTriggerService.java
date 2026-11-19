package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DiaryAIPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogDeviation;
import com.example.metame_backend.domain.diary.domain.MetacogDeviationAnalyzer;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse.InsightSource;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.common.KstTime;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MetacogTriggerService implements MetacogTriggerUseCase {

    private final MetacogTriggerRepositoryPort metacogTriggerRepository;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final DiaryAIPort diaryAIPort;
    private final Clock clock;

    @Override
    @Transactional
    public MetacogTriggerResponse createMetacogTrigger(UUID userId, CreateMetacogTriggerRequest request) {
        dailyRecordRepository.findById(request.recordId())
                .filter(r -> r.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));

        MetacogTrigger trigger = MetacogTrigger.builder()
                .userId(userId)
                .recordId(request.recordId())
                .domain(request.domain())
                .predictedScore(request.predictedScore())
                .predictedTimeMin(request.predictedTimeMin())
                .predictedSatisfaction(request.predictedSatisfaction())
                .build();
        trigger = metacogTriggerRepository.save(trigger);

        log.info("MetacogTrigger created: userId={}, triggerId={}", userId, trigger.getTriggerId());
        return MetacogTriggerResponse.of(trigger);
    }

    @Override
    @Transactional
    public MetacogTriggerResponse submitMetacogTriggerResult(UUID userId, UUID triggerId,
                                                             SubmitMetacogTriggerResultRequest request) {
        // 행 잠금으로 같은 트리거의 동시 결과 입력을 직렬화한다. 두 번째 요청은 첫 커밋 후 COMPLETED를 보고 409가 된다.
        MetacogTrigger trigger = metacogTriggerRepository.findByIdForUpdate(triggerId)
                .filter(t -> t.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
        if (trigger.getStatus() != TriggerStatus.PREDICTED) {
            throw new BusinessException(ErrorCode.METACOG_TRIGGER_INVALID_STATUS);
        }
        trigger = metacogTriggerRepository.save(
                trigger.submitResult(request.actualScore(), request.actualTimeMin(), request.actualSatisfaction()));

        log.info("MetacogTrigger result submitted: triggerId={}", triggerId);
        return MetacogTriggerResponse.of(trigger);
    }

    /**
     * AI 인사이트 생성이 실패하거나 빈 응답이면 결정적 대체 문구로 응답한다(200 유지).
     * 편차 수치는 AI와 무관하므로 항상 정확히 반환하고, insight_source로 출처를 구분한다.
     * AI 호출 동안 DB 트랜잭션을 열어 두지 않도록 트랜잭션 밖에서 실행한다(조회는 각자 짧게 수행된다).
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public MetacogTriggerReportResponse getMetacogTriggerReport(UUID userId, UUID triggerId) {
        MetacogTrigger trigger = findOwnedTrigger(triggerId, userId);
        String insight;
        InsightSource source;
        try {
            insight = diaryAIPort.generateMetacogInsight(trigger);
            if (insight == null || insight.isBlank()) {
                throw new IllegalStateException("AI returned an empty insight");
            }
            source = InsightSource.AI;
        } catch (RuntimeException e) {
            log.error("MetacogTrigger insight generation failed, using fallback: triggerId={}", triggerId, e);
            insight = fallbackInsight(trigger);
            source = InsightSource.FALLBACK;
        }
        return MetacogTriggerReportResponse.of(trigger, insight, source);
    }

    private String fallbackInsight(MetacogTrigger trigger) {
        if (!trigger.hasActualResult()) {
            return "아직 실제 결과가 입력되지 않았습니다.";
        }
        MetacogDeviation d = MetacogDeviation.of(trigger);
        return String.format("점수 편차 %+.1f점, 소요 시간 편차 %+.1f%%, 만족도 편차 %+.1f점입니다. "
                        + "예측과 실제의 차이를 함께 돌아봐 주세요.",
                d.scorePts(), d.timePct(), d.satisfactionPts());
    }

    @Override
    public MetacogDeviationsResponse getMetacogDeviations(UUID userId, MetacogDomain domain,
                                                          LocalDate from, LocalDate to,
                                                          Integer page, Integer size) {
        LocalDate end = to != null ? to : KstTime.today(clock);
        LocalDate start = from != null ? from : end.minusDays(MetacogDeviationAnalyzer.DEFAULT_PERIOD_DAYS - 1L);
        int pageNumber = page != null ? page : 0;
        int pageSize = size != null ? size : MetacogDeviationAnalyzer.DEFAULT_PAGE_SIZE;
        validateDeviationQuery(start, end, pageNumber, pageSize);

        // KST 날짜 [from 00:00, to+1 00:00) 을 저장 시간대 로컬 시각으로 바꿔 종료일을 포함한다.
        List<MetacogTrigger> completed = metacogTriggerRepository.findCompletedByUserBetween(
                userId, KstTime.storedStartOfDay(start), KstTime.storedStartOfDay(end.plusDays(1)));

        Map<MetacogDomain, List<MetacogTrigger>> byDomain = completed.stream()
                .collect(Collectors.groupingBy(MetacogTrigger::getDomain,
                        () -> new EnumMap<>(MetacogDomain.class), Collectors.toList()));

        List<MetacogDomain> targets = domain != null ? List.of(domain) : List.of(MetacogDomain.values());
        List<MetacogDeviationsResponse.DomainSeries> series = targets.stream()
                .map(d -> MetacogDeviationsResponse.seriesOf(d, byDomain.getOrDefault(d, List.of()),
                        pageNumber, pageSize))
                .toList();
        return new MetacogDeviationsResponse(start, end, series);
    }

    /** 입력 검증 실패마다 원인이 드러나는 고유 코드와 메시지를 준다. */
    private void validateDeviationQuery(LocalDate start, LocalDate end, int page, int size) {
        if (start.isAfter(end)) {
            throw new BusinessException(ErrorCode.METACOG_PERIOD_INVALID,
                    "조회 시작일(" + start + ")은 종료일(" + end + ")보다 늦을 수 없습니다.");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > MetacogDeviationAnalyzer.MAX_PERIOD_DAYS) {
            throw new BusinessException(ErrorCode.METACOG_PERIOD_TOO_LONG,
                    "조회 기간은 최대 " + MetacogDeviationAnalyzer.MAX_PERIOD_DAYS + "일까지 가능합니다. 요청하신 기간은 " + days + "일입니다.");
        }
        if (page < 0) {
            throw new BusinessException(ErrorCode.METACOG_PAGE_INVALID,
                    "페이지 번호는 0 이상이어야 합니다. 요청한 값: " + page);
        }
        if (size < 1 || size > MetacogDeviationAnalyzer.MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.METACOG_PAGE_SIZE_INVALID,
                    "페이지 크기는 1 이상 " + MetacogDeviationAnalyzer.MAX_PAGE_SIZE + " 이하여야 합니다. 요청한 값: " + size);
        }
    }

    /** 트리거가 없거나 다른 사용자의 것이면 존재를 드러내지 않도록 동일하게 404를 반환한다. */
    private MetacogTrigger findOwnedTrigger(UUID triggerId, UUID userId) {
        return metacogTriggerRepository.findById(triggerId)
                .filter(t -> t.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.METACOG_TRIGGER_NOT_FOUND));
    }
}
