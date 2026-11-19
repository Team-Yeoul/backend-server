package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.application.port.out.AccuracyLogRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserProfileRepositoryPort;
import com.example.metame_backend.domain.user.application.port.out.UserRepositoryPort;
import com.example.metame_backend.domain.user.domain.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

// 탈퇴 신청 후 보관 기간(빠른 삭제 30일 / 일반 삭제 120일)이 지난 계정을 완전 삭제하는 배치.
// 계정마다 별도 트랜잭션으로 처리하고, 한 계정의 실패가 나머지 계정 처리를 멈추지 않도록 격리한다.
// 사용자 소유 데이터 삭제 범위는 UserRepositoryAdapter.purge에 정리되어 있다 (FK가 없는 테이블은 명시적으로 삭제).
// 위기 감지 로그와 구독 기록은 삭제하지 않고 DB가 user_id를 NULL로 만든다 (V37 보존 정책).
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountPurgeScheduler {

    private final UserRepositoryPort userRepository;
    private final UserProfileRepositoryPort userProfileRepository;
    private final AccuracyLogRepositoryPort accuracyLogRepository;
    private final NicknameRepositoryPort nicknameRepository;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(cron = "0 0 3 * * *")
    public void purgeDueAccounts() {
        List<User> dueAccounts = userRepository.findAllDueForPurge(LocalDateTime.now());
        int purged = 0;
        int failed = 0;
        for (User user : dueAccounts) {
            UUID userId = user.getUserId();
            try {
                // @Transactional 메서드를 같은 빈에서 직접 호출하면 프록시를 거치지 않아 트랜잭션이 적용되지 않는다.
                // 그래서 TransactionTemplate으로 계정 단위 트랜잭션을 명시적으로 연다.
                transactionTemplate.executeWithoutResult(status -> purgeAccount(userId));
                purged++;
            } catch (RuntimeException e) {
                failed++;
                // 개인정보(이메일 등)는 로그에 남기지 않고 식별자만 기록한다
                log.error("Account purge failed: userId={}", userId, e);
            }
        }
        if (!dueAccounts.isEmpty()) {
            log.info("Account purge finished: purged={}, failed={}", purged, failed);
        }
    }

    private void purgeAccount(UUID userId) {
        userProfileRepository.deleteByUserId(userId);
        accuracyLogRepository.deleteByUserId(userId);
        nicknameRepository.deleteByUserId(userId);
        userRepository.purge(userId);
    }
}
