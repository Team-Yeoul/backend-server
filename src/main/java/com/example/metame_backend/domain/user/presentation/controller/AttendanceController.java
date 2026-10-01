package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.service.AttendanceService;
import com.example.metame_backend.global.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/v1/users/me/attendance")
@RequiredArgsConstructor
public class AttendanceController {
    private final AttendanceService service;

    @PostMapping
    public Map<String, Object> checkIn(@AuthenticationPrincipal CustomUserDetails user) {
        return Map.of("attendance_date", service.checkIn(user.getUserId()));
    }

    @GetMapping
    public Map<String, Object> list(@AuthenticationPrincipal CustomUserDetails user,
            @RequestParam("start_date") LocalDate start, @RequestParam("end_date") LocalDate end) {
        return Map.of("dates", service.dates(user.getUserId(), start, end), "timezone", "Asia/Seoul");
    }
}
