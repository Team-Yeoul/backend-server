package com.example.metame_backend.domain.objective.application.service;

import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.support.FakeDailyRecordRepository;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAIPort;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.presentation.dto.request.CreateObjectiveMirrorRequest;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorResponse;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterDetectionRepository;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterRepository;
import com.example.metame_backend.domain.objective.support.FakeObjectiveMirrorRepository;
import com.example.metame_backend.domain.objective.support.FakeUserMonsterRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(MockitoExtension.class)
@DisplayName("ObjectiveMirrorService 단위 테스트")
class ObjectiveMirrorServiceTest {

    @Mock
    private ObjectiveAIPort objectiveAIPort;

    private FakeObjectiveMirrorRepository objectiveMirrorRepository;
    private FakeMirrorMonsterRepository mirrorMonsterRepository;
    private FakeMirrorMonsterDetectionRepository mirrorMonsterDetectionRepository;
    private FakeUserMonsterRepository userMonsterRepository;
    private FakeDailyRecordRepository dailyRecordRepository;
    private ObjectiveMirrorService service;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        objectiveMirrorRepository = new FakeObjectiveMirrorRepository();
        mirrorMonsterRepository = new FakeMirrorMonsterRepository();
        mirrorMonsterDetectionRepository = new FakeMirrorMonsterDetectionRepository();
        userMonsterRepository = new FakeUserMonsterRepository(mirrorMonsterRepository);
        dailyRecordRepository = new FakeDailyRecordRepository();
        service = new ObjectiveMirrorService(
                objectiveMirrorRepository,
                mirrorMonsterRepository,
                mirrorMonsterDetectionRepository,
                userMonsterRepository,
                objectiveAIPort,
                dailyRecordRepository,
                new TransactionTemplate(org.mockito.Mockito.mock(PlatformTransactionManager.class)),
                new com.example.metame_backend.domain.notification.support.FakeNotificationUseCase());
    }

    private DailyRecord savedRecord(UUID ownerId) {
        DailyRecord record = DailyRecord.builder()
                .userId(ownerId)
                .createdAt(LocalDateTime.now())
                .recordedDate(LocalDate.now())
                .build();
        return dailyRecordRepository.save(record);
    }

    private MirrorMonster savedMonster(MonsterCode code, int minCount) {
        return mirrorMonsterRepository.save(MirrorMonster.builder()
                .monsterCode(code)
                .monsterDescription("desc")
                .category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1)
                .activeness((short) 1)
                .universality((short) 1)
                .maturity((short) 1)
                .baseRarityScore((short) 10)
                .baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of(code.name()), "min_count", minCount))
                .iconUrl("monsters/png/" + code.name() + "/1.png")
                .build());
    }

    @Nested
    @DisplayName("객관화 미러 생성")
    class CreateObjectiveMirror {

        @Test
        @DisplayName("태그 조건을 만족하는 몬스터가 있으면 감지되어 함께 반환된다")
        void success_detectsMonster() {
            DailyRecord record = savedRecord(userId);
            MirrorMonster monster = savedMonster(MonsterCode.EXTERNAL_BLAME, 1);
            given(objectiveAIPort.analyze("팀원 때문에 짜증났다"))
                    .willReturn(new ObjectiveAnalysisResult(
                            "팀 프로젝트에서 피로감을 경험했습니다", Map.of(MonsterCode.EXTERNAL_BLAME, 2)));

            ObjectiveMirrorResponse response = service.createObjectiveMirror(userId,
                    new CreateObjectiveMirrorRequest(record.getRecordId(), "팀원 때문에 짜증났다"));

            assertThat(response.mirror().objectiveFact()).isEqualTo("팀 프로젝트에서 피로감을 경험했습니다");
            assertThat(response.unlockedMonsters()).hasSize(1);
            assertThat(response.unlockedMonsters().get(0).monsterId()).isEqualTo(monster.getMonsterId());
            assertThat(response.unlockedMonsters().get(0).detectedMonsterCount()).isEqualTo(2);
            assertThat(userMonsterRepository.findByUserIdAndMonsterId(userId, monster.getMonsterId()))
                    .hasValueSatisfying(userMonster -> assertThat(userMonster.getMonsterCount()).isEqualTo(1));
        }

        @Test
        @DisplayName("태그 출현 횟수가 min_count에 못 미치면 감지되지 않는다")
        void belowMinCount_notDetected() {
            DailyRecord record = savedRecord(userId);
            savedMonster(MonsterCode.EXTERNAL_BLAME, 3);
            given(objectiveAIPort.analyze(any())).willReturn(new ObjectiveAnalysisResult("fact", Map.of(MonsterCode.EXTERNAL_BLAME, 2)));

            ObjectiveMirrorResponse response = service.createObjectiveMirror(userId,
                    new CreateObjectiveMirrorRequest(record.getRecordId(), "text"));

            assertThat(response.unlockedMonsters()).isEmpty();
        }

        @Test
        @DisplayName("아이콘 이미지가 없는 몬스터는 조건을 만족해도 감지·포획하지 않는다")
        void monsterWithoutIcon_notDetected() {
            DailyRecord record = savedRecord(userId);
            MirrorMonster monster = mirrorMonsterRepository.save(
                    savedMonster(MonsterCode.EXTERNAL_BLAME, 1).toBuilder().iconUrl(null).build());
            given(objectiveAIPort.analyze(any())).willReturn(new ObjectiveAnalysisResult("fact", Map.of(MonsterCode.EXTERNAL_BLAME, 2)));

            ObjectiveMirrorResponse response = service.createObjectiveMirror(userId,
                    new CreateObjectiveMirrorRequest(record.getRecordId(), "text"));

            assertThat(response.unlockedMonsters()).isEmpty();
            assertThat(userMonsterRepository.findByUserIdAndMonsterId(userId, monster.getMonsterId())).isEmpty();
        }

        @Test
        @DisplayName("이미 도감에 있는 몬스터를 다시 감지하면 개수가 누적된다")
        void secondDetection_incrementsCount() {
            DailyRecord record = savedRecord(userId);
            MirrorMonster monster = savedMonster(MonsterCode.EXTERNAL_BLAME, 1);
            given(objectiveAIPort.analyze(any())).willReturn(new ObjectiveAnalysisResult("fact", Map.of(MonsterCode.EXTERNAL_BLAME, 1)));

            service.createObjectiveMirror(userId, new CreateObjectiveMirrorRequest(record.getRecordId(), "text1"));
            service.createObjectiveMirror(userId, new CreateObjectiveMirrorRequest(record.getRecordId(), "text2"));

            assertThat(userMonsterRepository.findByUserIdAndMonsterId(userId, monster.getMonsterId()))
                    .hasValueSatisfying(userMonster -> assertThat(userMonster.getMonsterCount()).isEqualTo(2));
        }

        @Test
        @DisplayName("존재하지 않는 기록이면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void recordNotFound_throwsException() {
            assertThatThrownBy(() -> service.createObjectiveMirror(userId,
                    new CreateObjectiveMirrorRequest(UUID.randomUUID(), "text")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 기록이면 DIARY_RECORD_NOT_FOUND 예외가 발생한다")
        void otherUsersRecord_throwsException() {
            DailyRecord record = savedRecord(UUID.randomUUID());

            assertThatThrownBy(() -> service.createObjectiveMirror(userId,
                    new CreateObjectiveMirrorRequest(record.getRecordId(), "text")))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("객관화 미러 조회")
    class GetObjectiveMirror {

        @Test
        @DisplayName("정상 조회 시 감지된 몬스터 목록을 포함해 반환한다")
        void success() {
            DailyRecord record = savedRecord(userId);
            savedMonster(MonsterCode.EXTERNAL_BLAME, 1);
            given(objectiveAIPort.analyze(any())).willReturn(new ObjectiveAnalysisResult("fact", Map.of(MonsterCode.EXTERNAL_BLAME, 1)));
            ObjectiveMirrorResponse created = service.createObjectiveMirror(userId,
                    new CreateObjectiveMirrorRequest(record.getRecordId(), "text"));

            ObjectiveMirrorResponse response = service.getObjectiveMirror(userId, created.mirror().mirrorId());

            assertThat(response.unlockedMonsters()).hasSize(1);
        }

        @Test
        @DisplayName("존재하지 않는 미러면 OBJECTIVE_MIRROR_NOT_FOUND 예외가 발생한다")
        void notFound_throwsException() {
            assertThatThrownBy(() -> service.getObjectiveMirror(userId, UUID.randomUUID()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.OBJECTIVE_MIRROR_NOT_FOUND));
        }

        @Test
        @DisplayName("다른 사용자의 미러면 FORBIDDEN 예외가 발생한다")
        void otherUsersMirror_throwsException() {
            DailyRecord record = savedRecord(userId);
            given(objectiveAIPort.analyze(any())).willReturn(new ObjectiveAnalysisResult("fact", Map.of()));
            ObjectiveMirrorResponse created = service.createObjectiveMirror(userId,
                    new CreateObjectiveMirrorRequest(record.getRecordId(), "text"));

            assertThatThrownBy(() -> service.getObjectiveMirror(UUID.randomUUID(), created.mirror().mirrorId()))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                            .isEqualTo(ErrorCode.FORBIDDEN));
        }
    }

    @Nested
    @DisplayName("객관화 미러 목록 조회")
    class ListObjectiveMirrors {

        @Test
        @DisplayName("생성된 미러가 하나도 없으면 빈 목록을 반환한다")
        void empty_returnsEmptyList() {
            com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorListResponse response =
                    service.listObjectiveMirrors(userId, 1, 20);

            assertThat(response.mirrors()).isEmpty();
            assertThat(response.pageInfo().totalElements()).isEqualTo(0);
        }

        @Test
        @DisplayName("생성된 미러를 최신순으로 반환한다")
        void success() {
            DailyRecord record = savedRecord(userId);
            given(objectiveAIPort.analyze(any())).willReturn(new ObjectiveAnalysisResult("fact", Map.of()));
            service.createObjectiveMirror(userId, new CreateObjectiveMirrorRequest(record.getRecordId(), "text1"));
            service.createObjectiveMirror(userId, new CreateObjectiveMirrorRequest(record.getRecordId(), "text2"));

            var response = service.listObjectiveMirrors(userId, 1, 20);

            assertThat(response.mirrors()).hasSize(2);
            assertThat(response.pageInfo().totalElements()).isEqualTo(2);
        }
    }
}
