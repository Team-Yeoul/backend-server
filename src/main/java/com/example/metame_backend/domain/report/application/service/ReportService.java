package com.example.metame_backend.domain.report.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyQuestionRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.application.port.out.MetacogTriggerRepositoryPort;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyQuestionEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.DailyRecordEntity;
import com.example.metame_backend.domain.diary.infrastructure.entity.MetacogTriggerEntity;
import com.example.metame_backend.domain.report.application.port.in.ReportUseCase;
import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;
import com.example.metame_backend.domain.report.presentation.dto.request.CreateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.request.GenerateReportRequest;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportDetailResponse;
import com.example.metame_backend.domain.report.presentation.dto.response.ReportListResponse;
import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.AccuracyLogEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import com.example.metame_backend.domain.user.infrastructure.entity.UserProfileEntity;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService implements ReportUseCase {

    private static final int NICKNAME_UNLOCK_THRESHOLD = 80;
    private static final int MINIMUM_REPORT_DAYS = 14;
    private static final int DEFAULT_KEYWORD_LIMIT = 12;
    private static final Set<String> STOP_WORDS = Set.of(
            "그리고", "하지만", "그래서", "오늘", "어제", "내일", "정말", "너무", "많이", "조금", "하는",
            "했다", "해서", "있는", "없는", "같다", "때문", "나는", "내가", "나를", "우리", "이번",
            "the", "and", "for", "with", "that", "this", "was", "were", "are", "you", "me", "my"
    );

    private final ReportRepositoryPort reportRepository;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final DailyQuestionRepositoryPort dailyQuestionRepository;
    private final MetacogTriggerRepositoryPort metacogTriggerRepository;
    private final UserProfileRepositoryPort userProfileRepository;
    private final AccuracyLogRepositoryPort accuracyLogRepository;
    private final NicknameRepositoryPort nicknameRepository;

    @Override
    @Transactional
    public ReportDetailResponse createReport(UUID userId, CreateReportRequest request) {
        validateManualReportRequest(request);
        ReportEntity report = ReportEntity.builder()
                .userId(userId)
                .reportType(request.reportType())
                .content(request.content())
                .build();

        report = saveReport(report);
        log.info("Report created manually: userId={}, reportId={}", userId, report.getReportId());
        return ReportDetailResponse.of(report);
    }

    @Override
    @Transactional
    public ReportDetailResponse generateReport(UUID userId, GenerateReportRequest request) {
        GenerateReportRequest safeRequest = request != null ? request : new GenerateReportRequest(null, null, null);
        ReportType reportType = safeRequest.normalizedReportType();
        LocalDate endDate = safeRequest.endDate() != null ? safeRequest.endDate() : LocalDate.now();
        LocalDate startDate = safeRequest.startDate() != null ? safeRequest.startDate() : defaultStartDate(reportType, endDate);
        if (startDate.isAfter(endDate)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "startDate는 endDate보다 늦을 수 없습니다.");
        }
        if (reportRepository.existsByUserIdAndReportTypeAndPeriod(userId, reportType, startDate, endDate)) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
        }

        LocalDateTime startAt = startDate.atStartOfDay();
        LocalDateTime endAt = endDate.atTime(LocalTime.MAX);

        List<DailyRecordEntity> records = dailyRecordRepository
                .findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(userId, startAt, endAt);
        List<UUID> recordIds = records.stream()
                .map(DailyRecordEntity::getRecordId)
                .toList();
        List<DailyQuestionEntity> questions = recordIds.isEmpty()
                ? List.of()
                : dailyQuestionRepository.findByRecordIdIn(recordIds);
        List<MetacogTriggerEntity> triggers = metacogTriggerRepository
                .findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(userId, startAt, endAt);
        List<AccuracyLogEntity> accuracyLogs = accuracyLogRepository
                .findByUserIdAndCreatedAtBetweenOrderByCreatedAtAsc(userId, startAt, endAt);
        Optional<UserProfileEntity> profile = userProfileRepository.findByUserId(userId);

        Map<String, Integer> keywordFrequency = buildKeywordFrequency(profile, questions);
        AccuracySnapshot accuracy = resolveAccuracy(questions, triggers, accuracyLogs);
        NicknameMirrors nicknames = resolveNicknameMirrors(userId, profile, keywordFrequency, accuracy.currentAccuracy());

        Map<String, Object> content = buildReportContent(
                reportType,
                startDate,
                endDate,
                records,
                questions,
                triggers,
                accuracyLogs,
                profile,
                keywordFrequency,
                accuracy,
                nicknames
        );

        ReportEntity report = ReportEntity.builder()
                .userId(userId)
                .reportType(reportType)
                .content(content)
                .build();
        report = saveReport(report);

        log.info("Report generated: userId={}, reportId={}, type={}, records={}",
                userId, report.getReportId(), reportType, records.size());
        return ReportDetailResponse.of(report);
    }

    @Override
    public ReportListResponse listReports(
            UUID userId,
            ReportType reportType,
            int page,
            int size,
            LocalDate startDate,
            LocalDate endDate) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage - 1, safeSize);

        LocalDateTime startAt = startDate != null ? startDate.atStartOfDay() : null;
        LocalDateTime endAt = endDate != null ? endDate.atTime(LocalTime.MAX) : null;
        Page<ReportEntity> reportPage = reportRepository.search(userId, reportType, startAt, endAt, pageable);
        return ReportListResponse.of(reportPage);
    }

    @Override
    public ReportDetailResponse getReport(UUID userId, UUID reportId) {
        ReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND));
        if (!report.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return ReportDetailResponse.of(report);
    }

    private void validateManualReportRequest(CreateReportRequest request) {
        if (request == null || request.reportType() == null || request.content() == null || request.content().isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        if (request.content().containsKey("period")) {
            LocalDate startDate = parsePeriodDate(request.content(), "start_date");
            LocalDate endDate = parsePeriodDate(request.content(), "end_date");
            if (startDate == null || endDate == null) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "period에는 start_date와 end_date가 필요합니다.");
            }
            if (startDate.isAfter(endDate)) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "startDate는 endDate보다 늦을 수 없습니다.");
            }
        }
    }

    private ReportEntity saveReport(ReportEntity report) {
        try {
            return reportRepository.save(report);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_EXISTS);
        }
    }

    @SuppressWarnings("unchecked")
    private LocalDate parsePeriodDate(Map<String, Object> content, String key) {
        Object periodValue = content.get("period");
        if (!(periodValue instanceof Map<?, ?> period)) {
            return null;
        }
        Object value = ((Map<String, Object>) period).get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Map<String, Object> buildReportContent(
            ReportType reportType,
            LocalDate startDate,
            LocalDate endDate,
            List<DailyRecordEntity> records,
            List<DailyQuestionEntity> questions,
            List<MetacogTriggerEntity> triggers,
            List<AccuracyLogEntity> accuracyLogs,
            Optional<UserProfileEntity> profile,
            Map<String, Integer> keywordFrequency,
            AccuracySnapshot accuracy,
            NicknameMirrors nicknames
    ) {
        long spanDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        long activeDays = records.stream()
                .map(record -> record.getCreatedAt().toLocalDate())
                .distinct()
                .count();
        boolean minimumPeriodSatisfied = spanDays >= MINIMUM_REPORT_DAYS;
        boolean eligibleForReport = minimumPeriodSatisfied && !questions.isEmpty();
        double averageDepthScore = averageDepthScore(questions);
        double myselfMomentRate = ratio(questions.stream().filter(DailyQuestionEntity::isMyselfMoment).count(), questions.size());

        Map<String, Object> content = orderedMap();
        content.put("report_version", "report-me-v1");
        content.put("report_type", reportType.name());
        content.put("period", mapOf(
                "start_date", startDate.toString(),
                "end_date", endDate.toString(),
                "span_days", spanDays,
                "active_days", activeDays,
                "record_count", records.size(),
                "question_count", questions.size(),
                "metacog_trigger_count", triggers.size(),
                "minimum_period_days", MINIMUM_REPORT_DAYS,
                "minimum_period_satisfied", minimumPeriodSatisfied,
                "eligible_for_report", eligibleForReport
        ));
        content.put("report_me", buildReportMeSection(questions, triggers, keywordFrequency, accuracy, eligibleForReport));
        content.put("accuracy_gauge", buildAccuracyGauge(accuracy));
        content.put("profile_axes", buildProfileAxes(questions, triggers, averageDepthScore));
        content.put("strengths_and_weaknesses", buildStrengthsAndWeaknesses(questions, triggers, averageDepthScore, myselfMomentRate));
        content.put("interest_keyword_clusters", buildKeywordClusters(keywordFrequency, profile));
        content.put("energy_patterns", buildEnergyPatterns(questions, triggers));
        content.put("growth_indicator", buildGrowthIndicator(accuracy, accuracyLogs, averageDepthScore, myselfMomentRate));
        content.put("day_zero_comparison", buildDayZeroComparison(profile, questions, keywordFrequency, eligibleForReport));
        content.put("nickname_mirrors", nicknames.toMap());
        content.put("raw_signal_summary", mapOf(
                "average_depth_score", round1(averageDepthScore),
                "myself_moment_rate", round1(myselfMomentRate * 100),
                "answered_question_count", questions.stream().filter(q -> hasText(q.getUserAnswer())).count(),
                "tag_count", questions.stream()
                        .filter(q -> q.getUserAnswerTags() != null)
                        .mapToInt(q -> q.getUserAnswerTags().size())
                        .sum(),
                "completed_metacog_trigger_count", triggers.stream().filter(this::hasMetacogResult).count()
        ));
        return content;
    }

    private Map<String, Object> buildReportMeSection(
            List<DailyQuestionEntity> questions,
            List<MetacogTriggerEntity> triggers,
            Map<String, Integer> keywordFrequency,
            AccuracySnapshot accuracy,
            boolean eligibleForReport
    ) {
        List<String> keywords = keywordFrequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(5)
                .map(Map.Entry::getKey)
                .toList();
        double averageDepthScore = averageDepthScore(questions);
        double myselfMomentRate = ratio(questions.stream().filter(DailyQuestionEntity::isMyselfMoment).count(), questions.size());
        OptionalDoubleSummary mae = averageMetacogMae(triggers);

        List<Map<String, Object>> traits = new ArrayList<>();
        traits.add(signal(
                averageDepthScore >= 3.0 ? "생각을 길게 추적하는 사람" : "짧은 단서로 빠르게 기록하는 사람",
                averageDepthScore >= 3.0
                        ? "기록에 장면, 이유, 감정을 함께 남겨 자기 이해의 재료가 충분한 편입니다."
                        : "기록은 이어지고 있지만 판단 근거와 장면 설명이 더 쌓이면 리포트 정확도가 올라갑니다.",
                round1(averageDepthScore),
                firstEvidence(questions)
        ));
        traits.add(signal(
                myselfMomentRate >= 0.35 ? "나다움의 순간을 잘 포착하는 사람" : "나다움 단서를 더 찾아야 하는 사람",
                myselfMomentRate >= 0.35
                        ? "반복 기록 속에서 자신답다고 느낀 순간을 구분해내고 있습니다."
                        : "사건과 감정은 남아 있지만 그것이 왜 자신다운지에 대한 설명은 아직 적습니다.",
                round1(myselfMomentRate * 100),
                firstMyselfEvidence(questions)
        ));
        if (mae.present()) {
            traits.add(signal(
                    mae.value() <= 20.0 ? "예상과 실제를 비교할 줄 아는 사람" : "예상과 실제의 차이를 줄여가는 중인 사람",
                    mae.value() <= 20.0
                            ? "예측과 실제 결과를 함께 남겨 선택 기준을 점검하는 힘이 보입니다."
                            : "예상과 실제 결과 사이의 편차가 있어 다음 기록에서 판단 근거를 더 남기는 것이 좋습니다.",
                    round1(mae.value()),
                    null
            ));
        }

        return mapOf(
                "title", "격주 리포트미",
                "llm_status", "DISABLED_STUB",
                "llm_note", "LLM 키가 연결되면 이 규칙 기반 초안을 자연어 리포트 문장으로 재작성합니다.",
                "identity_summary", buildIdentitySummary(keywords, averageDepthScore, myselfMomentRate, accuracy.currentAccuracy()),
                "observed_traits", traits,
                "recommendations", buildReportMeRecommendations(averageDepthScore, myselfMomentRate, mae),
                "evidence_summary", mapOf(
                        "top_keywords", keywords,
                        "record_signal_count", questions.size(),
                        "metacog_signal_count", triggers.size(),
                        "eligible_for_report", eligibleForReport
                )
        );
    }

    private String buildIdentitySummary(
            List<String> keywords,
            double averageDepthScore,
            double myselfMomentRate,
            int currentAccuracy
    ) {
        String keywordSummary = keywords.isEmpty() ? "아직 뚜렷한 반복 키워드는 적지만" : "%s 같은 단어가 반복되고".formatted(String.join(", ", keywords));
        if (averageDepthScore >= 3.0 && myselfMomentRate >= 0.35) {
            return "최근 2주 기록을 보면, 사용자는 %s 자신의 감정과 행동을 꽤 구체적으로 관찰하는 사람입니다.".formatted(keywordSummary);
        }
        if (currentAccuracy >= NICKNAME_UNLOCK_THRESHOLD) {
            return "최근 2주 기록을 보면, 사용자는 %s 예측과 실제를 비교하며 자기 이해를 넓혀가는 사람입니다.".formatted(keywordSummary);
        }
        return "최근 2주 기록을 보면, 사용자는 %s 아직 자신을 설명할 근거를 차곡차곡 모으는 단계입니다.".formatted(keywordSummary);
    }

    private List<String> buildReportMeRecommendations(
            double averageDepthScore,
            double myselfMomentRate,
            OptionalDoubleSummary mae
    ) {
        List<String> recommendations = new ArrayList<>();
        if (averageDepthScore < 3.0) {
            recommendations.add("다음 2주 동안은 사건만 쓰지 말고 '왜 그렇게 생각했는지'를 한 문장 더 붙여보세요.");
        } else {
            recommendations.add("지금처럼 장면과 이유를 함께 남기면 다음 리포트에서 반복 패턴이 더 선명해집니다.");
        }
        if (myselfMomentRate < 0.35) {
            recommendations.add("하루 기록 중 하나에는 '이게 왜 나다운가'를 표시해보세요.");
        } else {
            recommendations.add("나다움 순간이 잘 쌓이고 있으니, 비슷한 순간이 반복되는 상황을 함께 적어보세요.");
        }
        if (mae.present() && mae.value() > 20.0) {
            recommendations.add("예상과 실제 차이가 컸던 활동은 다음번에 예상 근거를 먼저 적고 결과를 비교해보세요.");
        } else {
            recommendations.add("예상과 실제를 비교하는 기록을 유지하면 메타인지 정확도를 안정적으로 추적할 수 있습니다.");
        }
        return recommendations;
    }

    private Map<String, Object> buildAccuracyGauge(AccuracySnapshot accuracy) {
        return mapOf(
                "current_accuracy", accuracy.currentAccuracy(),
                "previous_accuracy", accuracy.previousAccuracy(),
                "accuracy_delta_point", accuracy.deltaPoint(),
                "growth_rate_percent", accuracy.growthRatePercent(),
                "nickname_unlock_threshold", NICKNAME_UNLOCK_THRESHOLD,
                "nickname_unlocked", accuracy.currentAccuracy() >= NICKNAME_UNLOCK_THRESHOLD,
                "basis", accuracy.basis()
        );
    }

    private Map<String, Object> buildProfileAxes(
            List<DailyQuestionEntity> questions,
            List<MetacogTriggerEntity> triggers,
            double averageDepthScore
    ) {
        long answerLengthSum = questions.stream()
                .map(DailyQuestionEntity::getUserAnswer)
                .filter(this::hasText)
                .mapToLong(String::length)
                .sum();
        double averageAnswerLength = ratio(answerLengthSum, questions.size());
        double negativeEmotionRate = ratio(questions.stream().filter(this::hasNegativeEmotion).count(), questions.size());
        double completedTriggerRate = ratio(triggers.stream().filter(this::hasMetacogResult).count(), triggers.size());

        Map<String, Long> domainCounts = triggers.stream()
                .collect(Collectors.groupingBy(t -> t.getDomain().name(), LinkedHashMap::new, Collectors.counting()));
        for (MetacogDomain domain : MetacogDomain.values()) {
            domainCounts.putIfAbsent(domain.name(), 0L);
        }

        return mapOf(
                "learning_style", averageDepthScore >= 3.0 ? "문제 풀이형" : "이론 선행형",
                "focus_pattern", averageAnswerLength >= 120 ? "장시간 유지형" : "짧고 강한 집중형",
                "emotion_recovery", negativeEmotionRate >= 0.35 ? "스트레스 흡수형" : "즉각 반응형",
                "decision_style", completedTriggerRate >= 0.5 ? "분석형" : "직관형",
                "domain_distribution", domainCounts
        );
    }

    private Map<String, Object> buildStrengthsAndWeaknesses(
            List<DailyQuestionEntity> questions,
            List<MetacogTriggerEntity> triggers,
            double averageDepthScore,
            double myselfMomentRate
    ) {
        List<Map<String, Object>> strengths = new ArrayList<>();
        List<Map<String, Object>> weaknesses = new ArrayList<>();

        if (averageDepthScore >= 3.0) {
            strengths.add(signal("서술형 사고 지속력", "평균 기록 깊이가 높아 생각의 근거와 장면을 함께 남기는 편입니다.", round1(averageDepthScore), firstEvidence(questions)));
        } else {
            weaknesses.add(signal("기록 깊이 보강 필요", "태그나 단답보다 맥락과 이유가 더 쌓이면 리포트 정확도가 올라갑니다.", round1(averageDepthScore), firstEvidence(questions)));
        }

        if (myselfMomentRate >= 0.35) {
            strengths.add(signal("자기 인식 포착", "나다움 순간을 반복해서 표시해 자신의 패턴을 발견하는 신호가 있습니다.", round1(myselfMomentRate * 100), firstMyselfEvidence(questions)));
        } else {
            weaknesses.add(signal("나다움 순간 데이터 부족", "감정과 사건은 쌓였지만 '왜 나다운지'에 대한 표시가 아직 적습니다.", round1(myselfMomentRate * 100), null));
        }

        OptionalDoubleSummary mae = averageMetacogMae(triggers);
        if (mae.present() && mae.value() <= 20.0) {
            strengths.add(signal("예측-실제 정합성", "메타인지 예측과 실제 결과의 편차가 안정적인 편입니다.", round1(mae.value()), null));
        } else if (mae.present()) {
            weaknesses.add(signal("예측 편차 관리", "예상과 실제 결과 사이의 차이가 커서 선택 기준을 더 기록해볼 필요가 있습니다.", round1(mae.value()), null));
        } else {
            weaknesses.add(signal("결과 검증 데이터 부족", "예측은 기록됐지만 실제 결과 입력이 부족해 의사결정 패턴 판단이 제한됩니다.", 0.0, null));
        }

        return mapOf("strengths", strengths, "weaknesses", weaknesses);
    }

    private Map<String, Object> buildKeywordClusters(Map<String, Integer> keywordFrequency, Optional<UserProfileEntity> profile) {
        List<String> positiveSeeds = new ArrayList<>();
        profile.ifPresent(p -> {
            addIfText(positiveSeeds, p.getSelfStrength());
            addIfText(positiveSeeds, p.getFavoriteThing());
        });

        List<String> topKeywords = keywordFrequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(DEFAULT_KEYWORD_LIMIT)
                .map(Map.Entry::getKey)
                .toList();

        List<Map<String, Object>> clusters = new ArrayList<>();
        clusters.add(mapOf(
                "label", "자주 언급한 관심사",
                "keywords", topKeywords,
                "positive", true
        ));
        clusters.add(mapOf(
                "label", "Day0 선호와 연결된 단서",
                "keywords", extractKeywords(positiveSeeds, 6),
                "positive", true
        ));
        return mapOf("top_keywords", topKeywords, "clusters", clusters);
    }

    private Map<String, Object> buildEnergyPatterns(List<DailyQuestionEntity> questions, List<MetacogTriggerEntity> triggers) {
        Map<String, Long> emotionCounts = questions.stream()
                .map(DailyQuestionEntity::getEmotionTag)
                .filter(this::hasText)
                .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));

        List<Map<String, Object>> vampireSignals = new ArrayList<>();
        emotionCounts.entrySet().stream()
                .filter(entry -> isNegativeEmotion(entry.getKey()))
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(3)
                .forEach(entry -> vampireSignals.add(mapOf(
                        "type", "emotion",
                        "label", entry.getKey(),
                        "count", entry.getValue(),
                        "description", "반복적으로 등장한 소모 감정입니다."
                )));

        triggers.stream()
                .filter(this::hasMetacogResult)
                .collect(Collectors.groupingBy(MetacogTriggerEntity::getDomain))
                .entrySet().stream()
                .map(entry -> mapOf(
                        "type", "domain",
                        "label", entry.getKey().name(),
                        "average_mae", round1(averageTriggerMae(entry.getValue())),
                        "average_actual_satisfaction", round1(entry.getValue().stream()
                                .filter(t -> t.getActualSatisfaction() != null)
                                .mapToDouble(MetacogTriggerEntity::getActualSatisfaction)
                                .average()
                                .orElse(0.0))
                ))
                .sorted(Comparator.comparing(signal -> -((Number) signal.get("average_mae")).doubleValue()))
                .limit(3)
                .forEach(vampireSignals::add);

        return mapOf(
                "emotion_counts", emotionCounts,
                "energy_vampires", vampireSignals,
                "energy_blocks", vampireSignals.stream()
                        .map(signal -> "%s 신호가 반복됩니다.".formatted(signal.get("label")))
                        .toList()
        );
    }

    private Map<String, Object> buildGrowthIndicator(
            AccuracySnapshot accuracy,
            List<AccuracyLogEntity> accuracyLogs,
            double averageDepthScore,
            double myselfMomentRate
    ) {
        double xpDelta = accuracyLogs.stream().mapToDouble(AccuracyLogEntity::getXpDelta).sum();
        double maeDelta = accuracyLogs.stream().mapToDouble(AccuracyLogEntity::getMaeDelta).sum();

        return mapOf(
                "previous_accuracy", accuracy.previousAccuracy(),
                "current_accuracy", accuracy.currentAccuracy(),
                "accuracy_delta_point", accuracy.deltaPoint(),
                "growth_rate_percent", accuracy.growthRatePercent(),
                "record_depth_average", round1(averageDepthScore),
                "myself_moment_rate", round1(myselfMomentRate * 100),
                "record_depth_xp_delta", round1(xpDelta),
                "mae_delta", round1(maeDelta),
                "summary", accuracy.deltaPoint() >= 0
                        ? "전 시점 대비 메타인지 정확도가 유지 또는 상승했습니다."
                        : "전 시점 대비 메타인지 정확도가 낮아져 최근 선택 기준을 다시 확인할 필요가 있습니다."
        );
    }

    private Map<String, Object> buildDayZeroComparison(
            Optional<UserProfileEntity> profile,
            List<DailyQuestionEntity> questions,
            Map<String, Integer> keywordFrequency,
            boolean eligibleForReport
    ) {
        List<String> topKeywords = keywordFrequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(4)
                .map(Map.Entry::getKey)
                .toList();
        String currentSummary = topKeywords.isEmpty()
                ? "아직 충분한 현재 데이터가 쌓이지 않았습니다."
                : "최근 기록은 %s 같은 단어를 중심으로 반복됩니다.".formatted(String.join(", ", topKeywords));

        Map<String, Object> comparison = orderedMap();
        comparison.put("unlocked", eligibleForReport);
        comparison.put("current_summary", currentSummary);
        comparison.put("delta_summary", eligibleForReport
                ? "Day0에 직접 소개한 모습과 현재 반복 데이터가 나란히 비교 가능한 상태입니다."
                : "최소 2주 이상의 기록이 쌓이면 Day0 소개와 현재 패턴을 더 정확히 비교합니다.");
        profile.ifPresentOrElse(p -> {
            comparison.put("user_first_sentence", p.getUserFirstSentence());
            comparison.put("self_strength", p.getSelfStrength());
            comparison.put("others_feedback", p.getOthersFeedback());
            comparison.put("favorite_thing", p.getFavoriteThing());
            comparison.put("ai_first_sentence", p.getAiFirstSentence());
            comparison.put("day_zero_summary", firstNonBlank(
                    p.getUserFirstSentence(),
                    "%s / %s / %s".formatted(p.getSelfStrength(), p.getOthersFeedback(), p.getFavoriteThing())
            ));
        }, () -> comparison.put("day_zero_summary", "온보딩 프로필이 아직 없습니다."));
        comparison.put("evidence_count", questions.size());
        return comparison;
    }

    private AccuracySnapshot resolveAccuracy(
            List<DailyQuestionEntity> questions,
            List<MetacogTriggerEntity> triggers,
            List<AccuracyLogEntity> accuracyLogs
    ) {
        if (!accuracyLogs.isEmpty()) {
            AccuracyLogEntity current = accuracyLogs.get(accuracyLogs.size() - 1);
            AccuracyLogEntity previous = accuracyLogs.size() >= 2 ? accuracyLogs.get(accuracyLogs.size() - 2) : current;
            int currentAccuracy = current.getAccuracyPercent();
            int previousAccuracy = previous.getAccuracyPercent();
            return new AccuracySnapshot(
                    currentAccuracy,
                    previousAccuracy,
                    currentAccuracy - previousAccuracy,
                    growthRate(previousAccuracy, currentAccuracy),
                    "ACCURACY_LOG"
            );
        }

        int estimated = estimateAccuracy(questions, triggers);
        return new AccuracySnapshot(estimated, estimated, 0, 0.0, "ESTIMATED_FROM_RECORDS");
    }

    private int estimateAccuracy(List<DailyQuestionEntity> questions, List<MetacogTriggerEntity> triggers) {
        double depth = averageDepthScore(questions);
        double depthScore = Math.min(55.0, depth / 4.0 * 55.0);
        double myselfScore = ratio(questions.stream().filter(DailyQuestionEntity::isMyselfMoment).count(), questions.size()) * 20.0;
        double triggerScore = Math.min(25.0, triggers.stream().filter(this::hasMetacogResult).count() * 5.0);
        return (int) Math.round(Math.min(100.0, depthScore + myselfScore + triggerScore));
    }

    private NicknameMirrors resolveNicknameMirrors(
            UUID userId,
            Optional<UserProfileEntity> profile,
            Map<String, Integer> keywordFrequency,
            int currentAccuracy
    ) {
        Optional<NicknameEntity> self = nicknameRepository
                .findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.SELF);
        Optional<NicknameEntity> others = nicknameRepository
                .findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.OTHERS);
        Optional<NicknameEntity> ai = nicknameRepository
                .findTopByUserIdAndNicknameTypeOrderByCreatedAtDesc(userId, NicknameType.AI);

        if (currentAccuracy >= NICKNAME_UNLOCK_THRESHOLD && ai.isEmpty()) {
            GeneratedNickname generated = generateAiNickname(profile, keywordFrequency);
            NicknameEntity saved = nicknameRepository.save(NicknameEntity.builder()
                    .userId(userId)
                    .nicknameType(NicknameType.AI)
                    .nickname(generated.nickname())
                    .reason(generated.reason())
                    .build());
            ai = Optional.of(saved);
        }

        return new NicknameMirrors(
                self.map(this::nicknameMap).orElse(null),
                ai.map(this::nicknameMap).orElse(null),
                others.map(this::nicknameMap).orElse(null),
                currentAccuracy >= NICKNAME_UNLOCK_THRESHOLD
        );
    }

    private GeneratedNickname generateAiNickname(Optional<UserProfileEntity> profile, Map<String, Integer> keywordFrequency) {
        String seed = keywordFrequency.keySet().stream().findFirst().orElse("패턴");
        String strength = profile.map(UserProfileEntity::getSelfStrength).filter(this::hasText).orElse(seed);

        String nickname;
        if (containsAny(strength, "공감", "친구", "사람", "관계")) {
            nickname = "따뜻한 연결자";
        } else if (containsAny(seed, "음악", "그림", "디자인", "창작", "콘텐츠")) {
            nickname = "감각 수집가";
        } else if (containsAny(strength, "분석", "계획", "문제", "해결")) {
            nickname = "차분한 해결사";
        } else {
            nickname = "조용한 관찰자";
        }

        return new GeneratedNickname(
                nickname,
                "반복 기록에서 드러난 강점과 감정 패턴을 바탕으로 생성한 별명입니다."
        );
    }

    private Map<String, Integer> buildKeywordFrequency(Optional<UserProfileEntity> profile, List<DailyQuestionEntity> questions) {
        Map<String, Integer> frequency = new HashMap<>();
        profile.ifPresent(p -> {
            addKeywords(frequency, p.getSelfStrength(), 2);
            addKeywords(frequency, p.getOthersFeedback(), 2);
            addKeywords(frequency, p.getFavoriteThing(), 3);
            addKeywords(frequency, p.getAiFirstSentence(), 1);
        });
        questions.forEach(question -> {
            addKeywords(frequency, question.getUserAnswer(), 1);
            addKeywords(frequency, question.getSceneDescription(), 1);
            addKeywords(frequency, question.getMyselfMomentDesc(), 2);
            addKeywords(frequency, question.getEmotionTag(), 2);
            if (question.getUserAnswerTags() != null) {
                question.getUserAnswerTags().forEach(tag -> addKeywords(frequency, tag, 3));
            }
        });
        return frequency;
    }

    private void addKeywords(Map<String, Integer> frequency, String text, int weight) {
        if (!hasText(text)) {
            return;
        }
        for (String keyword : extractKeywords(List.of(text), DEFAULT_KEYWORD_LIMIT)) {
            frequency.merge(keyword, weight, Integer::sum);
        }
    }

    private List<String> extractKeywords(List<String> texts, int limit) {
        Map<String, Integer> frequency = new HashMap<>();
        texts.stream()
                .filter(this::hasText)
                .flatMap(text -> List.of(text
                                .toLowerCase(Locale.ROOT)
                                .replaceAll("[^가-힣a-z0-9\\s]", " ")
                                .split("\\s+"))
                        .stream())
                .map(String::trim)
                .filter(token -> token.length() >= 2)
                .filter(token -> !STOP_WORDS.contains(token))
                .forEach(token -> frequency.merge(token, 1, Integer::sum));

        return frequency.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    private LocalDate defaultStartDate(ReportType reportType, LocalDate endDate) {
        return switch (reportType) {
            case REPORT_ME -> endDate.minusDays(MINIMUM_REPORT_DAYS - 1L);
            case WEEK -> endDate.minusDays(6);
            case MONTH -> endDate.minusDays(29);
            case MY_REPORT -> endDate.minusDays(MINIMUM_REPORT_DAYS - 1L);
        };
    }

    private Map<String, Object> nicknameMap(NicknameEntity nickname) {
        return mapOf(
                "nickname_type", nickname.getNicknameType().name(),
                "nickname", nickname.getNickname(),
                "reason", nickname.getReason(),
                "created_at", nickname.getCreatedAt() != null ? nickname.getCreatedAt().toString() : null
        );
    }

    private Map<String, Object> signal(String label, String description, double score, String evidence) {
        return mapOf(
                "label", label,
                "description", description,
                "score", score,
                "evidence", evidence
        );
    }

    private String firstEvidence(List<DailyQuestionEntity> questions) {
        return questions.stream()
                .map(q -> firstNonBlank(q.getSceneDescription(), q.getMyselfMomentDesc(), q.getUserAnswer()))
                .filter(this::hasText)
                .map(this::truncate)
                .findFirst()
                .orElse(null);
    }

    private String firstMyselfEvidence(List<DailyQuestionEntity> questions) {
        return questions.stream()
                .filter(DailyQuestionEntity::isMyselfMoment)
                .map(q -> firstNonBlank(q.getMyselfMomentDesc(), q.getSceneDescription(), q.getUserAnswer()))
                .filter(this::hasText)
                .map(this::truncate)
                .findFirst()
                .orElse(null);
    }

    private double averageDepthScore(List<DailyQuestionEntity> questions) {
        return questions.stream()
                .mapToInt(DailyQuestionEntity::getDepthScore)
                .average()
                .orElse(0.0);
    }

    private OptionalDoubleSummary averageMetacogMae(List<MetacogTriggerEntity> triggers) {
        List<MetacogTriggerEntity> completed = triggers.stream()
                .filter(this::hasMetacogResult)
                .toList();
        if (completed.isEmpty()) {
            return new OptionalDoubleSummary(false, 0.0);
        }
        return new OptionalDoubleSummary(true, averageTriggerMae(completed));
    }

    private double averageTriggerMae(List<MetacogTriggerEntity> triggers) {
        return triggers.stream()
                .filter(this::hasMetacogResult)
                .mapToDouble(trigger -> (safeDouble(trigger.getMaeScore())
                        + safeDouble(trigger.getMaeTime())
                        + safeDouble(trigger.getMaeSatisfaction())) / 3.0)
                .average()
                .orElse(0.0);
    }

    private boolean hasMetacogResult(MetacogTriggerEntity trigger) {
        return trigger.getActualScore() != null
                && trigger.getActualTimeMin() != null
                && trigger.getActualSatisfaction() != null;
    }

    private boolean hasNegativeEmotion(DailyQuestionEntity question) {
        return isNegativeEmotion(question.getEmotionTag());
    }

    private boolean isNegativeEmotion(String emotion) {
        return containsAny(emotion, "불안", "스트레스", "짜증", "분노", "우울", "피곤", "압박", "걱정", "긴장");
    }

    private boolean containsAny(String text, String... needles) {
        if (!hasText(text)) {
            return false;
        }
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private void addIfText(List<String> values, String value) {
        if (hasText(value)) {
            values.add(value);
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String truncate(String value) {
        if (value == null || value.length() <= 120) {
            return value;
        }
        return value.substring(0, 117) + "...";
    }

    private double safeDouble(Double value) {
        return value != null ? value : 0.0;
    }

    private double ratio(double numerator, double denominator) {
        return denominator > 0 ? numerator / denominator : 0.0;
    }

    private double growthRate(int previousAccuracy, int currentAccuracy) {
        return previousAccuracy > 0
                ? round1(((currentAccuracy - previousAccuracy) / (double) previousAccuracy) * 100.0)
                : 0.0;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private Map<String, Object> mapOf(Object... keyValues) {
        Map<String, Object> map = orderedMap();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private Map<String, Object> orderedMap() {
        return new LinkedHashMap<>();
    }

    private record AccuracySnapshot(
            int currentAccuracy,
            int previousAccuracy,
            int deltaPoint,
            double growthRatePercent,
            String basis
    ) {
    }

    private record NicknameMirrors(
            Map<String, Object> self,
            Map<String, Object> ai,
            Map<String, Object> others,
            boolean unlocked
    ) {
        Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("unlocked", unlocked);
            map.put("self", self);
            map.put("ai", ai);
            map.put("others", others);
            return map;
        }
    }

    private record GeneratedNickname(String nickname, String reason) {
    }

    private record OptionalDoubleSummary(boolean present, double value) {
    }
}
