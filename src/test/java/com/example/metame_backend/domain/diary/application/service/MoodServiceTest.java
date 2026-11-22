package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.domain.Mood;
import com.example.metame_backend.domain.diary.domain.MoodRecord;
import com.example.metame_backend.domain.diary.support.FakeMoodRecordRepository;
import com.example.metame_backend.global.common.KstTime;
import com.example.metame_backend.global.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("MoodService 단위 테스트")
class MoodServiceTest {

    private final UUID userId = UUID.randomUUID();
    private MoodService moodService;

    @BeforeEach
    void setUp() {
        moodService = new MoodService(new FakeMoodRecordRepository());
    }

    @Test
    @DisplayName("오늘 기분을 기록하고 같은 날 다시 기록하면 덮어쓴다")
    void recordsAndOverwritesSameDay() {
        LocalDate today = LocalDate.now(KstTime.KST);
        moodService.recordMood(userId, today, Mood.NEUTRAL);
        MoodRecord updated = moodService.recordMood(userId, today, Mood.PLEASANT);

        assertThat(updated.mood()).isEqualTo(Mood.PLEASANT);
        assertThat(moodService.getMoods(userId, today, today))
                .singleElement()
                .satisfies(r -> assertThat(r.mood()).isEqualTo(Mood.PLEASANT));
    }

    @Test
    @DisplayName("아직 오지 않은 날짜의 기분은 거부한다")
    void rejectsFutureDate() {
        assertThatThrownBy(() -> moodService.recordMood(userId, LocalDate.now(KstTime.KST).plusDays(1), Mood.NEUTRAL))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("기간이 거꾸로이거나 366일을 넘으면 거부한다")
    void rejectsInvalidRange() {
        LocalDate today = LocalDate.now(KstTime.KST);
        assertThatThrownBy(() -> moodService.getMoods(userId, today, today.minusDays(1)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> moodService.getMoods(userId, today.minusDays(366), today))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("점수와 한글 이름은 앱 화면 번호와 같다")
    void moodScoresMatchAppScreen() {
        assertThat(Mood.VERY_UNPLEASANT.getScore()).isZero();
        assertThat(Mood.NEUTRAL.getScore()).isEqualTo(2);
        assertThat(Mood.VERY_PLEASANT.getScore()).isEqualTo(4);
        assertThat(Mood.PLEASANT.getLabel()).isEqualTo("기분 좋음");
    }
}
