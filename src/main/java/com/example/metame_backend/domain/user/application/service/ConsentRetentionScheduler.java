package com.example.metame_backend.domain.user.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** 철회된 동의 이력의 보관 기간(3년)이 지나면 매일 새벽에 지운다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConsentRetentionScheduler {

    private final ConsentService consentService;

    @Scheduled(cron = "0 30 4 * * *")
    public void purgeExpiredWithdrawals() {
        int removed = consentService.purgeExpiredWithdrawals(LocalDateTime.now());
        if (removed > 0) {
            log.info("Withdrawn consent records purged: count={}", removed);
        }
    }
}
