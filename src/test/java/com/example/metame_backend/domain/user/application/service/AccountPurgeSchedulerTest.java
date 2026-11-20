package com.example.metame_backend.domain.user.application.service;

import com.example.metame_backend.domain.user.domain.AccuracyLog;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.ScoreBasis;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserProfile;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.support.FakeAccuracyLogRepository;
import com.example.metame_backend.domain.user.support.FakeNicknameRepository;
import com.example.metame_backend.domain.user.support.FakeUserProfileRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("AccountPurgeScheduler 단위 테스트")
class AccountPurgeSchedulerTest {

    private FakeUserRepository userRepository;
    private FakeUserProfileRepository userProfileRepository;
    private FakeAccuracyLogRepository accuracyLogRepository;
    private FakeNicknameRepository nicknameRepository;
    private AccountPurgeScheduler scheduler;

    private UUID userId;

    @BeforeEach
    void setUp() {
        userRepository = new FakeUserRepository();
        userProfileRepository = new FakeUserProfileRepository();
        accuracyLogRepository = new FakeAccuracyLogRepository();
        nicknameRepository = new FakeNicknameRepository();
        scheduler = new AccountPurgeScheduler(
                userRepository, userProfileRepository, accuracyLogRepository, nicknameRepository, transactionTemplate());

        userId = UUID.randomUUID();
    }

    // 단위 테스트에서는 실제 DB 트랜잭션이 없으므로 no-op 트랜잭션 매니저로 TransactionTemplate을 구성한다
    private TransactionTemplate transactionTemplate() {
        return new TransactionTemplate(mock(PlatformTransactionManager.class));
    }

    private User withdrawnUser(LocalDateTime deletedAt) {
        return withdrawnUser(deletedAt, false);
    }

    private User withdrawnUser(LocalDateTime deletedAt, boolean fastDeleteRequested) {
        return User.builder()
                .userId(userId)
                .email("withdrawn_" + userId + "@deleted.metame.local")
                .passwordHash("hash")
                .role(UserRole.USER)
                .deletedAt(deletedAt)
                .fastDeleteRequested(fastDeleteRequested)
                .build();
    }

    @Nested
    @DisplayName("보관 기간이 지난 계정 완전 삭제")
    class PurgeDueAccounts {

        @Test
        @DisplayName("한 계정의 삭제가 실패해도 나머지 계정은 계속 삭제한다")
        void oneFailure_doesNotStopBatch() {
            UUID failingId = UUID.randomUUID();
            UUID healthyId = UUID.randomUUID();
            FakeUserRepository flakyRepository = new FakeUserRepository() {
                @Override
                public void purge(UUID id) {
                    if (id.equals(failingId)) {
                        throw new IllegalStateException("simulated failure");
                    }
                    super.purge(id);
                }
            };
            flakyRepository.save(User.builder()
                    .userId(failingId).email("fail_" + failingId + "@deleted.metame.local")
                    .passwordHash("hash").role(UserRole.USER)
                    .deletedAt(LocalDateTime.now().minusDays(121)).build());
            flakyRepository.save(User.builder()
                    .userId(healthyId).email("ok_" + healthyId + "@deleted.metame.local")
                    .passwordHash("hash").role(UserRole.USER)
                    .deletedAt(LocalDateTime.now().minusDays(121)).build());
            AccountPurgeScheduler isolatedScheduler = new AccountPurgeScheduler(
                    flakyRepository, userProfileRepository, accuracyLogRepository, nicknameRepository,
                    transactionTemplate());

            isolatedScheduler.purgeDueAccounts();

            assertThat(flakyRepository.existsById(healthyId)).isFalse();
            assertThat(flakyRepository.findAllDueForPurge(LocalDateTime.now().plusDays(1)))
                    .extracting(User::getUserId).containsExactly(failingId);
        }

        @Test
        @DisplayName("보관 기간이 지난 계정과 관련 데이터를 전부 삭제한다")
        void success() {
            userRepository.save(withdrawnUser(LocalDateTime.now().minusDays(121)));
            userProfileRepository.save(UserProfile.builder().userId(userId).selfStrength("강점").build());
            accuracyLogRepository.save(AccuracyLog.builder()
                    .userId(userId).accuracyPercent(BigDecimal.valueOf(50)).xpDelta(1.0).maeDelta(1.0)
                    .scoreBasis(ScoreBasis.BOTH).build());
            nicknameRepository.save(Nickname.builder()
                    .userId(userId).nicknameType(NicknameType.SELF)
                    .monsterId(UUID.randomUUID()).reason("이유").createdBy(userId).build());

            scheduler.purgeDueAccounts();

            assertThat(userRepository.findAllDueForPurge(LocalDateTime.now().plusDays(1))).isEmpty();
            assertThat(userProfileRepository.existsByUserId(userId)).isFalse();
            assertThat(accuracyLogRepository.findTopByUserIdOrderByCreatedAtDesc(userId)).isEmpty();
            assertThat(nicknameRepository.findByUserId(userId, PageRequest.of(0, 10)).getContent()).isEmpty();
        }

        @Test
        @DisplayName("보관 기간이 아직 지나지 않은 계정은 삭제하지 않는다")
        void notYetDue_doesNotPurge() {
            userRepository.save(withdrawnUser(LocalDateTime.now().minusDays(10)));

            scheduler.purgeDueAccounts();

            assertThat(userRepository.findById(userId)).isEmpty(); // 탈퇴 신청 상태라 findById로는 여전히 안 보임
            assertThat(userRepository.findAllDueForPurge(LocalDateTime.now().plusDays(111))).hasSize(1);
        }

        @Test
        @DisplayName("탈퇴 신청을 한 적 없는 계정은 대상에서 제외된다")
        void activeAccount_notTargeted() {
            userRepository.save(User.builder()
                    .userId(userId).email("active@example.com")
                    .passwordHash("hash").role(UserRole.USER).build());

            scheduler.purgeDueAccounts();

            assertThat(userRepository.existsById(userId)).isTrue();
        }

        @Test
        @DisplayName("빠른 삭제를 신청한 계정은 30일만 지나도 삭제 대상이 된다")
        void fastDeleteAccount_dueAfter30Days() {
            userRepository.save(withdrawnUser(LocalDateTime.now().minusDays(31), true));

            scheduler.purgeDueAccounts();

            assertThat(userRepository.findAllDueForPurge(LocalDateTime.now().plusDays(1))).isEmpty();
        }

        @Test
        @DisplayName("빠른 삭제를 신청했어도 30일이 안 지났으면 삭제하지 않는다")
        void fastDeleteAccount_notYetDue() {
            userRepository.save(withdrawnUser(LocalDateTime.now().minusDays(10), true));

            scheduler.purgeDueAccounts();

            assertThat(userRepository.findAllDueForPurge(LocalDateTime.now().plusDays(21))).hasSize(1);
        }
    }
}
