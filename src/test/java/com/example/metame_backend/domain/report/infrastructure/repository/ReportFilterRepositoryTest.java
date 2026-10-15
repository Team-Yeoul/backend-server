package com.example.metame_backend.domain.report.infrastructure.repository;

import com.example.metame_backend.domain.report.domain.ReportType;
import com.example.metame_backend.domain.report.infrastructure.entity.ReportEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.test.database.replace=NONE",
        "spring.datasource.url=jdbc:h2:mem:report_filters;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
class ReportFilterRepositoryTest {
    @Autowired ReportJpaRepository repository;
    private final UUID userId = UUID.randomUUID();
    private final LocalDateTime start = LocalDate.of(2026, 9, 1).atStartOfDay();

    @BeforeEach
    void seed() {
        save(userId, ReportType.WEEKLY, start.minusDays(1));
        save(userId, ReportType.WEEKLY, start);
        save(userId, ReportType.MONTHLY, start.plusHours(1));
        save(userId, ReportType.WEEKLY, start.plusDays(1));
        save(UUID.randomUUID(), ReportType.WEEKLY, start);
        repository.flush();
    }

    @Test
    void appliesAllFiltersAndCountsBeforePagination() {
        var page = repository.findByFilters(userId, ReportType.WEEKLY, start, start.plusDays(1),
                PageRequest.of(0, 1));
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getCreatedAt()).isEqualTo(start.plusDays(1));
    }

    @Test
    void supportsNullFiltersAndSingleEndedDates() {
        assertThat(repository.findByFilters(userId, null, null, null, PageRequest.of(0, 20))
                .getTotalElements()).isEqualTo(4);
        assertThat(repository.findByFilters(userId, ReportType.WEEKLY, null, start, PageRequest.of(0, 20))
                .getTotalElements()).isEqualTo(2);
        assertThat(repository.findByFilters(userId, null, start, null, PageRequest.of(0, 20))
                .getTotalElements()).isEqualTo(3);
    }

    private void save(UUID owner, ReportType type, LocalDateTime createdAt) {
        repository.save(ReportEntity.builder().userId(owner).reportType(type).content(Map.of())
                .periodStart(createdAt.toLocalDate()).periodEnd(createdAt.toLocalDate())
                .nicknameUnlocked(false).dayZeroUnlocked(false).createdAt(createdAt)
                .updatedAt(createdAt).build());
    }
}
