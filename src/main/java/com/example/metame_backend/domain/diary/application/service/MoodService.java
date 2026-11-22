package com.example.metame_backend.domain.diary.application.service;

import com.example.metame_backend.domain.diary.application.port.in.MoodUseCase;
import com.example.metame_backend.domain.diary.application.port.out.MoodRecordRepositoryPort;
import com.example.metame_backend.domain.diary.domain.Mood;
import com.example.metame_backend.domain.diary.domain.MoodRecord;
import com.example.metame_backend.global.common.KstTime;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MoodService implements MoodUseCase {

    /** 한 번에 조회할 수 있는 최대 기간(일). 달력 한 해치면 충분하다. */
    static final int MAX_RANGE_DAYS = 366;

    private final MoodRecordRepositoryPort moodRecordRepository;

    @Override
    @Transactional
    public MoodRecord recordMood(UUID userId, LocalDate date, Mood mood) {
        // 날짜는 사용자가 달력에서 고른 날(KST 기준)이다. 아직 오지 않은 날의 기분은 받지 않는다.
        if (date.isAfter(LocalDate.now(KstTime.KST))) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "아직 오지 않은 날짜의 기분은 기록할 수 없습니다.");
        }
        MoodRecord record = new MoodRecord(userId, date, mood, LocalDateTime.now());
        moodRecordRepository.save(record);
        return record;
    }

    @Override
    public List<MoodRecord> getMoods(UUID userId, LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "from은 to보다 늦을 수 없습니다.");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_RANGE_DAYS) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "조회 기간은 최대 %d일입니다.".formatted(MAX_RANGE_DAYS));
        }
        return moodRecordRepository.findAllByUserIdAndDateBetween(userId, from, to);
    }
}
