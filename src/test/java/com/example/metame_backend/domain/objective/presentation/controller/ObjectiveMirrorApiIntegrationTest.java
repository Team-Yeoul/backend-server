package com.example.metame_backend.domain.objective.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.diary.domain.DailyRecord;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.infrastructure.ai_client.BedrockObjectiveAIClient;
import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import com.example.metame_backend.domain.objective.infrastructure.repository.MirrorMonsterJpaRepository;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.entity.UserEntity;
import com.example.metame_backend.domain.user.infrastructure.repository.JpaUserRepository;
import com.example.metame_backend.global.ai.BedrockClaudeClient;
import com.example.metame_backend.global.ai.BedrockFlowClient;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 객관화 미러 API 통합 테스트: 실제 Controller(보안 필터 포함) → Service → Bedrock 클라이언트(실제) → 저장소 → DB.
 * AWS 경계(BedrockFlowClient, BedrockClaudeClient)만 가짜다. 실제 AWS를 호출하지 않는다.
 * 기본은 H2(PostgreSQL 모드)이고, 환경변수로 데이터소스를 바꾸면 로컬 PostgreSQL(Flyway 적용)에서 같은 테스트를 돌린다.
 */
@SpringBootTest(properties = {
        "ai.provider=bedrock",
        "ai.bedrock.region=ap-northeast-2",
        "ai.bedrock.model-id=test-model-not-called",
        "ai.bedrock.flow.objective-mirror.enabled=true",
        "ai.bedrock.flow.objective-mirror.flow-id=A34MVR82SN",
        "ai.bedrock.flow.objective-mirror.alias-id=WVMYD4YU9M",
        // 운영 application.yml과 같은 JSON·OSIV 설정 (테스트용 application.yml이 운영 설정을 가리므로 명시)
        "spring.jackson.property-naming-strategy=SNAKE_CASE",
        "spring.jackson.default-property-inclusion=non_null",
        "spring.jpa.open-in-view=false",
        "spring.datasource.url=${OBJECTIVE_IT_DATASOURCE_URL:jdbc:h2:mem:objective_it;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}"
})
@AutoConfigureMockMvc
@DisplayName("객관화 미러 API 통합 테스트 (Controller → Service → DB)")
class ObjectiveMirrorApiIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    // 실제 Flow 호출(A34MVR82SN/WVMYD4YU9M)에 쓴 가상 입력과 PASS 응답의 objective_observation
    private static final String ORIGINAL =
            "팀 회의에서 내 아이디어를 설명했는데 아무도 반응하지 않았다. 3시간 동안 그 장면만 계속 떠올랐고, 내가 뭔가 잘못 말한 것 같다.";
    private static final String FLOW_OBSERVATION = "사용자는 팀 회의에서 자신의 아이디어를 설명했다. "
            + "그 이후 참석자들로부터 반응을 받지 못했다고 기록했다. 사용자는 이후 3시간 동안 그 장면을 떠올렸다고 표현했다. "
            + "사용자는 자신이 뭔가 잘못 말한 것 같다고 생각했다.";
    private static final String CLAUDE_FACT = "사용자는 팀 회의에서 아이디어를 설명한 뒤 반응을 받지 못했다고 기록했다.";

    @Autowired private MockMvc mockMvc;
    @Autowired private JpaUserRepository users;
    @Autowired private DailyRecordRepositoryPort records;
    @Autowired private MirrorMonsterJpaRepository monsters;
    @Autowired private BedrockObjectiveAIClient objectiveAi;
    @Autowired private DataSource dataSource;

    @MockitoBean private BedrockFlowClient bedrockFlowClient;
    @MockitoBean private BedrockClaudeClient bedrockClaudeClient;

    private JdbcTemplate jdbc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final List<String> aiCallStates = new CopyOnWriteArrayList<>();
    private UUID externalBlameId;
    private UUID userA;
    private UUID userB;
    private UUID recordA;

    @BeforeEach
    void setUp() throws Exception {
        jdbc = new JdbcTemplate(dataSource);
        ReflectionTestUtils.setField(objectiveAi, "objectiveMirrorFlowEnabled", true);
        if (jdbc.queryForObject("SELECT count(*) FROM mirror_monsters WHERE monster_code = 'EXTERNAL_BLAME'", Integer.class) == 0) {
            // H2는 Flyway를 쓰지 않아 V25 카탈로그가 없다. PostgreSQL에서는 V25 시드를 그대로 쓴다
            monsters.save(MirrorMonsterEntity.fromDomain(MirrorMonster.builder()
                    .monsterCode(MonsterCode.EXTERNAL_BLAME).monsterDescription("남탓")
                    .stageTitles(Map.of("1", "칭호")).category(MonsterCategory.COGNITIVE)
                    .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                    .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                    .conditionType(ConditionType.PATTERN_COUNT)
                    .conditionValue(Map.of("tags", List.of("EXTERNAL_BLAME"), "min_count", 1))
                    .build()));
        }
        externalBlameId = jdbc.queryForObject(
                "SELECT monster_id FROM mirror_monsters WHERE monster_code = 'EXTERNAL_BLAME'", UUID.class);
        userA = newUser();
        userB = newUser();
        recordA = newRecord(userA);
        flowReturns(flowResponse("PASS", FLOW_OBSERVATION));
        claudeReturns(claudeJson(CLAUDE_FACT));
    }

    @AfterEach
    void cleanUp() {
        ReflectionTestUtils.setField(objectiveAi, "objectiveMirrorFlowEnabled", true);
        for (UUID id : createdUsers) {
            jdbc.update("DELETE FROM mirror_monster_detections WHERE mirror_id IN "
                    + "(SELECT mirror_id FROM objective_mirrors WHERE user_id = ?)", id);
            for (String table : List.of("objective_mirrors", "user_monsters", "daily_records", "users")) {
                jdbc.update("DELETE FROM " + table + " WHERE user_id = ?", id);
            }
        }
    }

    private UUID newUser() {
        UUID id = users.save(UserEntity.builder().email(UUID.randomUUID() + "@example.invalid").passwordHash("hash")
                .role(UserRole.USER).birthDate(LocalDate.of(2000, 1, 1)).build()).getUserId();
        createdUsers.add(id);
        return id;
    }

    private UUID newRecord(UUID userId) {
        LocalDateTime now = LocalDateTime.now();
        return records.save(DailyRecord.builder().userId(userId).createdAt(now).recordedAt(now)
                .recordedDate(now.toLocalDate()).build()).getRecordId();
    }

    // AI 호출 시점의 상태: 트랜잭션 여부, 이 스레드에 묶인 자원(커넥션 등) 수, 풀 전체의 사용 중 커넥션 수
    private void recordAiCall(String kind) {
        aiCallStates.add(kind + "(tx=" + TransactionSynchronizationManager.isActualTransactionActive()
                + ",bound=" + TransactionSynchronizationManager.getResourceMap().size()
                + ",active=" + activeConnections() + ")");
    }

    private int activeConnections() {
        try {
            return dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonNode flowResponse(String validation, String observation) throws Exception {
        String output = MAPPER.writeValueAsString(Map.of(
                "objective_observation", observation, "fact_preserved", true)).replaceFirst("}$", ",\"monster_mapping\":null}");
        return MAPPER.readTree("{\"validation\":\"%s\",\"errors\":[],\"final_output\":%s,\"corrected_output\":%s}"
                .formatted(validation, output, validation.equals("FAIL") ? output : "null"));
    }

    private static String claudeJson(String fact) throws Exception {
        return MAPPER.writeValueAsString(Map.of("objective_fact", fact, "tag_counts", Map.of("EXTERNAL_BLAME", 1)));
    }

    private void flowReturns(JsonNode response) {
        willAnswer(invocation -> {
            recordAiCall("flow");
            return response;
        }).given(bedrockFlowClient).invoke(eq("A34MVR82SN"), eq("WVMYD4YU9M"), any());
    }

    private void claudeReturns(String raw) {
        willAnswer(invocation -> {
            recordAiCall("claude");
            return raw;
        }).given(bedrockClaudeClient).invoke(anyString(), anyInt());
    }

    private MvcResult create(UUID userId, UUID recordId) throws Exception {
        String body = MAPPER.writeValueAsString(Map.of("record_id", recordId.toString(), "original_emotion", ORIGINAL));
        return mockMvc.perform(post("/v1/objective-mirrors").with(user(new CustomUserDetails(userId, "USER")))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private static JsonNode json(MvcResult result) throws Exception {
        return MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String storedFact(UUID userId) {
        return jdbc.queryForObject("SELECT objective_fact FROM objective_mirrors WHERE user_id = ?", String.class, userId);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private long capturedCount(UUID userId) {
        List<Long> counts = jdbc.queryForList("SELECT monster_count FROM user_monsters WHERE user_id = ? AND monster_id = ?",
                Long.class, userId, externalBlameId);
        return counts.isEmpty() ? 0 : counts.get(0);
    }

    @Test
    @DisplayName("생성 → 저장 → 조회: 201, 실제 Flow 문장 저장, 몬스터 감지·도감 등록, 단건·목록 조회가 일치하고 AI 호출 중에는 트랜잭션·커넥션 점유가 없다")
    void createStoresAndReturnsMirror() throws Exception {
        MvcResult created = create(userA, recordA);

        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        JsonNode body = json(created);
        String mirrorId = body.path("mirror").path("mirror_id").asText();
        assertThat(body.path("mirror").path("objective_fact").asText()).isEqualTo(FLOW_OBSERVATION);
        assertThat(body.path("mirror").path("original_emotion").asText()).isEqualTo(ORIGINAL);
        assertThat(body.path("unlocked_monsters").findValuesAsText("monster_code")).contains("EXTERNAL_BLAME");
        assertThat(storedFact(userA)).isEqualTo(FLOW_OBSERVATION);
        assertThat(capturedCount(userA)).isEqualTo(1);

        JsonNode fetched = json(mockMvc.perform(get("/v1/objective-mirrors/" + mirrorId)
                .with(user(new CustomUserDetails(userA, "USER")))).andReturn());
        assertThat(fetched.path("mirror").path("objective_fact").asText()).isEqualTo(FLOW_OBSERVATION);
        assertThat(fetched.path("unlocked_monsters").findValuesAsText("monster_code")).contains("EXTERNAL_BLAME");
        JsonNode list = json(mockMvc.perform(get("/v1/objective-mirrors")
                .with(user(new CustomUserDetails(userA, "USER")))).andReturn());
        assertThat(list.path("mirrors").findValuesAsText("mirror_id")).containsExactly(mirrorId);

        assertThat(aiCallStates).hasSize(2).allMatch(state -> state.endsWith("(tx=false,bound=0,active=0)"));
        assertThat(activeConnections()).isZero();
    }

    @Test
    @DisplayName("FAIL + corrected_output(final과 같음)이면 수정된 Flow 문장을 저장한다")
    void failWithCorrectedOutputStoresCorrection() throws Exception {
        String corrected = "사용자는 팀 회의에서 아이디어를 설명했고 3시간 동안 그 장면을 떠올렸다고 기록했다.";
        flowReturns(flowResponse("FAIL", corrected));

        assertThat(create(userA, recordA).getResponse().getStatus()).isEqualTo(201);
        assertThat(storedFact(userA)).isEqualTo(corrected);
    }

    @Test
    @DisplayName("Flow 문장이 원문에 없는 시간을 덧붙이면 버리고, 검증을 통과한 Claude 문장을 저장한다")
    void flowSentenceWithAddedTimeIsReplacedByClaude() throws Exception {
        flowReturns(flowResponse("PASS", "사용자는 어제 오후 팀 회의에서 아이디어를 설명했다."));

        assertThat(create(userA, recordA).getResponse().getStatus()).isEqualTo(201);
        assertThat(storedFact(userA)).isEqualTo(CLAUDE_FACT);
    }

    @Test
    @DisplayName("Flow가 실패하고 Claude 문장도 사실 검증에 걸리면 500 EXTERNAL_LLM_FAILED이고 미러·감지·도감을 저장하지 않는다 (원문 저장 안 함)")
    void noUsableSentenceFailsWithoutSaving() throws Exception {
        willAnswer(invocation -> {
            throw new IllegalStateException("Bedrock Flow invocation timed out after 90s");
        }).given(bedrockFlowClient).invoke(eq("A34MVR82SN"), eq("WVMYD4YU9M"), any());
        claudeReturns(claudeJson("사용자는 회의에서 10번 무시당했다고 기록했다."));

        MvcResult result = create(userA, recordA);

        assertThat(result.getResponse().getStatus()).isEqualTo(500);
        assertThat(json(result).path("code").asText()).isEqualTo("EXTERNAL_LLM_FAILED");
        assertThat(count("SELECT count(*) FROM objective_mirrors WHERE user_id = ?", userA)).isZero();
        assertThat(capturedCount(userA)).isZero();
    }

    @Test
    @DisplayName("Flow가 꺼져 있으면(기본 설정) Flow를 부르지 않고, 코드블록으로 감싼 Claude 응답의 문장을 저장한다")
    void flowDisabledUsesClaude() throws Exception {
        ReflectionTestUtils.setField(objectiveAi, "objectiveMirrorFlowEnabled", false);
        claudeReturns("```json\n" + claudeJson(CLAUDE_FACT) + "\n```");

        assertThat(create(userA, recordA).getResponse().getStatus()).isEqualTo(201);
        assertThat(storedFact(userA)).isEqualTo(CLAUDE_FACT);
        verify(bedrockFlowClient, never()).invoke(any(), any(), any());
    }

    @Test
    @DisplayName("사용자 격리: 남의 기록으로는 생성할 수 없고(404, AI 호출 없음), 남의 미러는 조회할 수 없으며(403) 목록에도 보이지 않는다")
    void usersAreIsolated() throws Exception {
        MvcResult foreignRecord = create(userB, recordA);
        assertThat(foreignRecord.getResponse().getStatus()).isEqualTo(404);
        assertThat(json(foreignRecord).path("code").asText()).isEqualTo("DIARY_RECORD_NOT_FOUND");
        verify(bedrockFlowClient, never()).invoke(any(), any(), any());
        verify(bedrockClaudeClient, never()).invoke(anyString(), anyInt());

        String mirrorId = json(create(userA, recordA)).path("mirror").path("mirror_id").asText();
        MvcResult foreignMirror = mockMvc.perform(get("/v1/objective-mirrors/" + mirrorId)
                .with(user(new CustomUserDetails(userB, "USER")))).andReturn();
        assertThat(foreignMirror.getResponse().getStatus()).isEqualTo(403);
        assertThat(json(foreignMirror).path("code").asText()).isEqualTo("FORBIDDEN");
        JsonNode listOfB = json(mockMvc.perform(get("/v1/objective-mirrors")
                .with(user(new CustomUserDetails(userB, "USER")))).andReturn());
        assertThat(listOfB.path("mirrors").size()).isZero();
    }

    @Test
    @DisplayName("인증 없이는 생성·조회가 거부되고, record_id가 없으면 400이며 둘 다 AI를 부르지 않는다")
    void unauthenticatedAndInvalidRequestsAreRejected() throws Exception {
        int postStatus = mockMvc.perform(post("/v1/objective-mirrors").contentType(MediaType.APPLICATION_JSON)
                .content("{\"record_id\":\"" + recordA + "\",\"original_emotion\":\"x\"}")).andReturn().getResponse().getStatus();
        int listStatus = mockMvc.perform(get("/v1/objective-mirrors")).andReturn().getResponse().getStatus();
        int missingRecord = mockMvc.perform(post("/v1/objective-mirrors").with(user(new CustomUserDetails(userA, "USER")))
                .contentType(MediaType.APPLICATION_JSON).content("{\"original_emotion\":\"x\"}"))
                .andReturn().getResponse().getStatus();

        assertThat(postStatus).isIn(401, 403);
        assertThat(listStatus).isIn(401, 403);
        assertThat(missingRecord).isEqualTo(400);
        verify(bedrockFlowClient, never()).invoke(any(), any(), any());
        verify(bedrockClaudeClient, never()).invoke(anyString(), anyInt());
    }

    @Test
    @DisplayName("같은 사용자가 같은 몬스터를 동시에 잡아도(AI가 동시에 끝남) 두 요청 모두 201이고 도감 개수가 빠짐없이 쌓인다 (처음 잡기·이미 있는 행 모두)")
    void concurrentCapturesAreNotLost() throws Exception {
        for (int round = 1; round <= 3; round++) {
            CountDownLatch bothAnalyzing = new CountDownLatch(2);
            willAnswer(invocation -> {
                bothAnalyzing.countDown();
                bothAnalyzing.await(10, TimeUnit.SECONDS);
                return claudeJson(CLAUDE_FACT);
            }).given(bedrockClaudeClient).invoke(anyString(), anyInt());

            ExecutorService executor = Executors.newFixedThreadPool(2);
            try {
                Future<MvcResult> first = executor.submit(() -> create(userA, recordA));
                Future<MvcResult> second = executor.submit(() -> create(userA, recordA));
                assertThat(List.of(first.get(30, TimeUnit.SECONDS).getResponse().getStatus(),
                        second.get(30, TimeUnit.SECONDS).getResponse().getStatus())).containsExactly(201, 201);
            } finally {
                executor.shutdownNow();
            }
            assertThat(capturedCount(userA)).as("round %d", round).isEqualTo(2L * round);
        }
        assertThat(count("SELECT count(*) FROM objective_mirrors WHERE user_id = ?", userA)).isEqualTo(6);
    }
}
