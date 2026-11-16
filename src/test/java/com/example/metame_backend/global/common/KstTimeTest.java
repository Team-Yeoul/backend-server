package com.example.metame_backend.global.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.TimeZone;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("KstTime 시간대 변환")
class KstTimeTest {

    private TimeZone original;

    @BeforeEach
    void saveDefault() {
        original = TimeZone.getDefault();
    }

    @AfterEach
    void restoreDefault() {
        TimeZone.setDefault(original);
    }

    @Test
    @DisplayName("DST 종료로 겹치는 LA의 01:30은 두 순간이며, 저장 후 KST로 바꿔도 서로 다른 시각이 된다")
    void bothOccurrencesOfOverlappingLocalTimeStayDistinct() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
        ZoneId la = ZoneId.of("America/Los_Angeles");
        ZonedDateTime earlier = ZonedDateTime.of(LocalDateTime.parse("2026-11-01T01:30"), la);
        ZonedDateTime later = earlier.withLaterOffsetAtOverlap();

        assertThat(earlier.getOffset()).isEqualTo(ZoneOffset.of("-07:00")); // PDT
        assertThat(later.getOffset()).isEqualTo(ZoneOffset.of("-08:00"));   // PST
        assertThat(earlier.toInstant()).isNotEqualTo(later.toInstant());

        LocalDateTime storedEarlier = LocalDateTime.ofInstant(earlier.toInstant(), KstTime.STORAGE);
        LocalDateTime storedLater = LocalDateTime.ofInstant(later.toInstant(), KstTime.STORAGE);

        assertThat(storedEarlier).isNotEqualTo(storedLater);
        // 08:30Z = KST 17:30, 09:30Z = KST 18:30
        assertThat(KstTime.toKst(storedEarlier)).isEqualTo(LocalDateTime.parse("2026-11-01T17:30"));
        assertThat(KstTime.toKst(storedLater)).isEqualTo(LocalDateTime.parse("2026-11-01T18:30"));
    }

    @Test
    @DisplayName("KST 날짜 경계는 JVM 시간대와 무관하게 같은 순간을 가리킨다")
    void dayBoundaryIndependentOfJvmZone() {
        LocalDate day = LocalDate.parse("2026-03-10");
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        LocalDateTime inUtc = KstTime.storedStartOfDay(day);
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        LocalDateTime inNy = KstTime.storedStartOfDay(day);

        // KST 2026-03-10 00:00 = UTC 2026-03-09 15:00 (JVM 시간대와 무관)
        assertThat(inUtc).isEqualTo(LocalDateTime.parse("2026-03-09T15:00"));
        assertThat(inNy).isEqualTo(inUtc);
    }

    @Test
    @DisplayName("저장된 UTC 시각을 KST로 바꾸면 왕복 변환이 원래 값과 같다")
    void roundTrip() {
        LocalDateTime kst = LocalDateTime.parse("2026-07-15T23:45:10");
        assertThat(KstTime.toKst(KstTime.storedFromKst(kst))).isEqualTo(kst);
    }

    @Test
    @DisplayName("오늘 날짜는 Clock 순간을 KST로 본 날짜다")
    void todayUsesKstDate() {
        Clock lateUtc = Clock.fixed(Instant.parse("2026-11-16T15:30:00Z"), ZoneOffset.UTC);
        assertThat(KstTime.today(lateUtc)).isEqualTo(LocalDate.parse("2026-11-17"));
    }

    @Test
    @DisplayName("null은 null로 변환한다")
    void nullStaysNull() {
        assertThat(KstTime.toKst(null)).isNull();
    }
}
