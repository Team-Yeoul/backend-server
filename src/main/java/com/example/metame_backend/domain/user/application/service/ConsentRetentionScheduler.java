package com.example.metame_backend.domain.user.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/** 철회된 동의 이력의 보관 기간(3년)이 지나면 매일 새벽에 지운다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConsentRetentionScheduler {

    private final ConsentService consentService;

    /** 1개월 보관이 끝난 민감정보를 사용자 단위로 파기한다. 한 사용자가 실패해도 나머지는 계속 처리한다. */
    @Scheduled(cron = "0 40 4 * * *")
    public void executeDelayedSensitiveDeletions() {
        LocalDateTime now = LocalDateTime.now();
        int done = 0;
        for (UUID userId : consentService.findDueSensitiveDeletionUserIds(now)) {
            try {
                if (consentService.executeDueSensitiveDeletion(userId, now)) {
                    done++;
                }
            } catch (RuntimeException e) {
                log.error("Delayed sensitive deletion failed: userId={}", userId, e);
            }
        }
        if (done > 0) {
            log.info("Delayed sensitive deletions executed: count={}", done);
        }
    }

    @Scheduled(cron = "0 30 4 * * *")
    public void purgeExpiredWithdrawals() {
        int removed = consentService.purgeExpiredWithdrawals(LocalDateTime.now());
        if (removed > 0) {
            log.info("Withdrawn consent records purged: count={}", removed);
        }
    }
}
