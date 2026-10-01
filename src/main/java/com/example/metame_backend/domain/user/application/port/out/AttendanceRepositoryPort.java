package com.example.metame_backend.domain.user.application.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AttendanceRepositoryPort {
    void checkIn(UUID userId, LocalDate date);
    List<LocalDate> dates(UUID userId, LocalDate start, LocalDate end);
}
