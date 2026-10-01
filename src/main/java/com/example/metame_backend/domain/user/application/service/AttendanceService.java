package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.out.AttendanceRepositoryPort;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AttendanceService {
    private final AttendanceRepositoryPort repository;
    private final Clock clock;

    @Transactional
    public LocalDate checkIn(UUID userId) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Seoul")));
        repository.checkIn(userId, today);
        return today;
    }

    public List<LocalDate> dates(UUID userId, LocalDate start, LocalDate end) {
        if (start.isAfter(end) || start.plusYears(1).isBefore(end)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        return repository.dates(userId, start, end);
    }
}
