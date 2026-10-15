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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

// 탈퇴 신청 후 보관 기간(빠른 삭제 30일 / 일반 삭제 120일)이 지난 계정을 완전 삭제하는 배치.
// 성향 프로필/정확도 로그/닉네임을 먼저 지우고 계정을 삭제하며, 그 외 사용자 소유 데이터(다이어리
// 기록, 리포트, 객관화 미러/몬스터 등)는 users 삭제 시 DB의 ON DELETE CASCADE로 함께 제거된다.
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountPurgeScheduler {

    private final UserRepositoryPort userRepository;
    private final UserProfileRepositoryPort userProfileRepository;
    private final AccuracyLogRepositoryPort accuracyLogRepository;
    private final NicknameRepositoryPort nicknameRepository;

    @Scheduled(cron = "0 0 3 * * *")
    public void purgeDueAccounts() {
        List<User> dueAccounts = userRepository.findAllDueForPurge(LocalDateTime.now());
        for (User user : dueAccounts) {
            purgeAccount(user.getUserId());
        }
        if (!dueAccounts.isEmpty()) {
            log.info("Purged {} withdrawn account(s)", dueAccounts.size());
        }
    }

    @Transactional
    public void purgeAccount(UUID userId) {
        userProfileRepository.deleteByUserId(userId);
        accuracyLogRepository.deleteByUserId(userId);
        nicknameRepository.deleteByUserId(userId);
        userRepository.purge(userId);
    }
}
