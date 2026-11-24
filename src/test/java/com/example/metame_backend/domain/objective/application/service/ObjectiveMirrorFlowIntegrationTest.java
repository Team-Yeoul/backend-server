package com.example.metame_backend.domain.objective.application.service;

import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.diary.support.FakeDailyRecordRepository;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import com.example.metame_backend.domain.objective.infrastructure.ai_client.BedrockObjectiveAIClient;
import com.example.metame_backend.domain.objective.presentation.dto.request.CreateObjectiveMirrorRequest;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorResponse;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterDetectionRepository;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterRepository;
import com.example.metame_backend.domain.objective.support.FakeObjectiveMirrorRepository;
import com.example.metame_backend.domain.objective.support.FakeUserMonsterRepository;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * ObjectiveMirrorService + 실제 BedrockObjectiveAIClient(Flow 활성화). AWS 호출은 Claude/Flow Mock으로 대체한다.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("객관화 미러 Flow → 저장·몬스터 판정 흐름 테스트")
class ObjectiveMirrorFlowIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String ORIGINAL = "팀장이 또 내 보고서를 무시했다. 나만 늘 손해 보는 것 같다.";

    @Mock private BedrockClaudeClient bedrockClaudeClient;
    @Mock private BedrockFlowClient bedrockFlowClient;

    private FakeObjectiveMirrorRepository mirrors;
    private FakeMirrorMonsterDetectionRepository detections;
    private FakeDailyRecordRepository records;
    private ObjectiveMirrorService service;
    private MirrorMonster externalBlame;

    private final UUID owner = UUID.randomUUID();
    private final UUID otherUser = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mirrors = new FakeObjectiveMirrorRepository();
        detections = new FakeMirrorMonsterDetectionRepository();
        records = new FakeDailyRecordRepository();
        FakeMirrorMonsterRepository monsters = new FakeMirrorMonsterRepository();
        externalBlame = monsters.save(MirrorMonster.builder()
                .monsterCode(MonsterCode.EXTERNAL_BLAME).monsterDescription("남탓")
                .stageTitles(Map.of("1", "칭호")).category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of("EXTERNAL_BLAME"), "min_count", 2))
                .iconUrl("monsters/png/EXTERNAL_BLAME/1.png")
                .build());
        BedrockObjectiveAIClient ai = new BedrockObjectiveAIClient(
                bedrockClaudeClient, MAPPER, bedrockFlowClient, true, "A34MVR82SN", "WVMYD4YU9M");
        service = new ObjectiveMirrorService(mirrors, monsters, detections,
                new FakeUserMonsterRepository(monsters), ai, records,
                new TransactionTemplate(org.mockito.Mockito.mock(PlatformTransactionManager.class)),
                new com.example.metame_backend.domain.notification.support.FakeNotificationUseCase());
    }

    private DailyRecord recordOf(UUID userId) {
        return records.save(DailyRecord.builder().userId(userId).createdAt(LocalDateTime.now()).build());
    }

    @Test
    @DisplayName("Flow 문장이 미러에 저장되고, 몬스터 판정은 Claude 태그 집계로 그대로 동작한다")
    void flowObservationSavedAndMonsterDetected() throws Exception {
        DailyRecord record = recordOf(owner);
        given(bedrockClaudeClient.invoke(anyString(), eq(800))).willReturn("""
                {"objective_fact":"레거시 문장","tag_counts":{"EXTERNAL_BLAME":2}}""");
        given(bedrockFlowClient.invoke(eq("A34MVR82SN"), eq("WVMYD4YU9M"), any())).willReturn(MAPPER.readTree("""
                {"validation":"PASS","final_output":{"objective_observation":"사용자는 팀장이 보고서에 답하지 않았다고 기록했다.",
                 "fact_preserved":true,"monster_mapping":null}}"""));

        ObjectiveMirrorResponse response = service.createObjectiveMirror(
                owner, new CreateObjectiveMirrorRequest(record.getRecordId(), ORIGINAL));

        ObjectiveMirror saved = mirrors.findById(response.mirror().mirrorId()).orElseThrow();
        assertThat(saved.getObjectiveFact()).isEqualTo("사용자는 팀장이 보고서에 답하지 않았다고 기록했다.");
        assertThat(saved.getOriginalEmotion()).isEqualTo(ORIGINAL);
        assertThat(saved.getUserId()).isEqualTo(owner);
        assertThat(detections.findByMirrorId(saved.getMirrorId())).singleElement().satisfies(detection -> {
            assertThat(detection.getMonsterId()).isEqualTo(externalBlame.getMonsterId());
            assertThat(detection.getDetectedMonsterCount()).isEqualTo(2);
        });
    }

    @Test
    @DisplayName("다른 사용자의 기록으로 요청하면 AI(Claude·Flow)를 호출하지 않고 거부한다")
    void otherUsersRecord_rejectedBeforeAi() {
        DailyRecord othersRecord = recordOf(otherUser);

        assertThatThrownBy(() -> service.createObjectiveMirror(
                owner, new CreateObjectiveMirrorRequest(othersRecord.getRecordId(), ORIGINAL)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DIARY_RECORD_NOT_FOUND));
        verifyNoInteractions(bedrockClaudeClient, bedrockFlowClient);
        assertThat(mirrors.findAllByUserId(owner, org.springframework.data.domain.PageRequest.of(0, 10)).getContent()).isEmpty();
    }

    @Test
    @DisplayName("Flow와 Claude가 모두 실패하면 미러·몬스터를 저장하지 않고 EXTERNAL_LLM_FAILED로 실패한다 (원문 저장 안 함)")
    void noObjectiveFact_failsWithoutSaving() {
        DailyRecord record = recordOf(owner);
        given(bedrockFlowClient.invoke(eq("A34MVR82SN"), eq("WVMYD4YU9M"), any()))
                .willThrow(new IllegalStateException("Bedrock Flow invocation failed"));
        given(bedrockClaudeClient.invoke(anyString(), eq(800))).willThrow(new IllegalStateException("Bedrock error"));

        assertThatThrownBy(() -> service.createObjectiveMirror(
                owner, new CreateObjectiveMirrorRequest(record.getRecordId(), ORIGINAL)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_LLM_FAILED));
        assertThat(mirrors.findAllByUserId(owner, org.springframework.data.domain.PageRequest.of(0, 10)).getContent()).isEmpty();
    }

    @Test
    @DisplayName("Claude가 objective_fact 없이 태그만 주고 Flow도 실패하면 원문을 저장하지 않고 실패한다")
    void claudeWithoutFact_failsWithoutSaving() {
        DailyRecord record = recordOf(owner);
        given(bedrockFlowClient.invoke(eq("A34MVR82SN"), eq("WVMYD4YU9M"), any()))
                .willThrow(new IllegalStateException("Bedrock Flow invocation failed"));
        given(bedrockClaudeClient.invoke(anyString(), eq(800))).willReturn("{\"tag_counts\":{\"EXTERNAL_BLAME\":2}}");

        assertThatThrownBy(() -> service.createObjectiveMirror(
                owner, new CreateObjectiveMirrorRequest(record.getRecordId(), ORIGINAL)))
                .isInstanceOf(BusinessException.class);
        assertThat(mirrors.findAllByUserId(owner, org.springframework.data.domain.PageRequest.of(0, 10)).getContent()).isEmpty();
    }

    @Test
    @DisplayName("Claude가 실패해도 Flow 문장이 유효하면 미러가 저장된다")
    void claudeFailure_savesFlowObservation() throws Exception {
        DailyRecord record = recordOf(owner);
        given(bedrockFlowClient.invoke(eq("A34MVR82SN"), eq("WVMYD4YU9M"), any())).willReturn(MAPPER.readTree("""
                {"validation":"PASS","final_output":{"objective_observation":"사용자는 팀장이 보고서에 답하지 않았다고 기록했다.",
                 "fact_preserved":true,"monster_mapping":null}}"""));
        given(bedrockClaudeClient.invoke(anyString(), eq(800))).willThrow(new IllegalStateException("Bedrock error"));

        ObjectiveMirrorResponse response = service.createObjectiveMirror(
                owner, new CreateObjectiveMirrorRequest(record.getRecordId(), ORIGINAL));

        assertThat(mirrors.findById(response.mirror().mirrorId()).orElseThrow().getObjectiveFact())
                .isEqualTo("사용자는 팀장이 보고서에 답하지 않았다고 기록했다.");
    }
}
