package com.example.metame_backend.domain.report.support;

import com.example.metame_backend.domain.report.application.port.out.ReportRepositoryPort;
import com.example.metame_backend.domain.report.domain.Report;
import com.example.metame_backend.domain.report.domain.ReportType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class FakeReportRepository implements ReportRepositoryPort {

    private final Map<UUID, Report> store = new LinkedHashMap<>();

    @Override
    public Page<Report> findByFilters(UUID userId, ReportType reportType, LocalDateTime startAt,
                                    LocalDateTime endAt, Pageable pageable) {
        List<Report> filtered = store.values().stream()
                .filter(r -> r.getUserId().equals(userId))
                .filter(r -> reportType == null || r.getReportType() == reportType)
                .filter(r -> startAt == null || !r.getCreatedAt().isBefore(startAt))
                .filter(r -> endAt == null || r.getCreatedAt().isBefore(endAt))
                .sorted(Comparator.comparing(Report::getCreatedAt).reversed())
                .toList();
        return toPage(filtered, pageable);
    }

    @Override
    public boolean existsByUserIdAndCreatedAtBetween(UUID userId, LocalDateTime fromInclusive, LocalDateTime toExclusive) {
        return store.values().stream()
                .anyMatch(r -> r.getUserId().equals(userId)
                        && r.getCreatedAt() != null
                        && !r.getCreatedAt().isBefore(fromInclusive)
                        && r.getCreatedAt().isBefore(toExclusive));
    }

    @Override
    public boolean existsByUserIdAndReportTypeAndPeriodStart(UUID userId, ReportType reportType, LocalDate periodStart) {
        return store.values().stream()
                .anyMatch(r -> r.getUserId().equals(userId)
                        && r.getReportType() == reportType
                        && r.getPeriodStart().equals(periodStart));
    }

    // 단일 스레드 Fake이므로 잠금은 할 일이 없다. 잠금 호출 여부는 실제 어댑터 테스트에서 확인한다.
    @Override
    public void lockUserForReportGeneration(UUID userId) {
    }

    @Override
    public Report save(Report report) {
        Report toStore = report;
        if (report.getReportId() == null) {
            toStore = Report.builder()
                    .reportId(UUID.randomUUID())
                    .userId(report.getUserId())
                    .reportType(report.getReportType())
                    .content(report.getContent())
                    .periodStart(report.getPeriodStart())
                    .periodEnd(report.getPeriodEnd())
                    .accuracy(report.getAccuracy())
                    .nicknameUnlocked(report.getNicknameUnlocked())
                    .nicknameSelf(report.getNicknameSelf())
                    .nicknameOthers(report.getNicknameOthers())
                    .nicknameAI(report.getNicknameAI())
                    .dayZeroUnlocked(report.getDayZeroUnlocked())
                    .createdAt(report.getCreatedAt())
                    .updatedAt(report.getUpdatedAt())
                    .build();
        }
        store.put(toStore.getReportId(), toStore);
        return toStore;
    }

    @Override
    public Optional<Report> findById(UUID reportId) {
        return Optional.ofNullable(store.get(reportId));
    }

    @Override
    public Page<Report> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable) {
        List<Report> filtered = store.values().stream()
                .filter(r -> r.getUserId().equals(userId))
                .sorted(Comparator.comparing(Report::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        return toPage(filtered, pageable);
    }

    @Override
    public Page<Report> findByUserIdAndReportTypeOrderByCreatedAtDesc(UUID userId, ReportType reportType, Pageable pageable) {
        List<Report> filtered = store.values().stream()
                .filter(r -> r.getUserId().equals(userId) && r.getReportType() == reportType)
                .sorted(Comparator.comparing(Report::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        return toPage(filtered, pageable);
    }

    @Override
    public Page<Report> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(
            UUID userId, LocalDateTime startAt, LocalDateTime endAt, Pageable pageable) {
        List<Report> filtered = store.values().stream()
                .filter(r -> r.getUserId().equals(userId)
                        && r.getCreatedAt() != null
                        && !r.getCreatedAt().isBefore(startAt)
                        && !r.getCreatedAt().isAfter(endAt))
                .sorted(Comparator.comparing(Report::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        return toPage(filtered, pageable);
    }

    private Page<Report> toPage(List<Report> filtered, Pageable pageable) {
        int start = (int) pageable.getOffset();
        if (start >= filtered.size()) {
            return new PageImpl<>(List.of(), pageable, filtered.size());
        }
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        return new PageImpl<>(filtered.subList(start, end), pageable, filtered.size());
    }
}
