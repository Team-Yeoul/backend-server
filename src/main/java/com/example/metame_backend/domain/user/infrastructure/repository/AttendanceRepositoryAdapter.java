package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.AttendanceRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AttendanceRepositoryAdapter implements AttendanceRepositoryPort {
    private final JdbcClient jdbc;

    public void checkIn(UUID userId, LocalDate date) {
        jdbc.sql("INSERT INTO attendance_records(user_id, attendance_date) VALUES (:user, :date) ON CONFLICT DO NOTHING")
                .param("user", userId).param("date", date).update();
    }

    public List<LocalDate> dates(UUID userId, LocalDate start, LocalDate end) {
        return jdbc.sql("SELECT attendance_date FROM attendance_records WHERE user_id=:user AND attendance_date BETWEEN :start AND :end ORDER BY attendance_date")
                .param("user", userId).param("start", start).param("end", end).query(LocalDate.class).list();
    }
}
