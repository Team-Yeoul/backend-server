package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.infrastructure.entity.MirrorMonsterEntity;
import com.example.metame_backend.domain.objective.infrastructure.repository.MirrorMonsterJpaRepository;
import com.example.metame_backend.domain.user.domain.FirstSentencePolicy;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.infrastructure.ai_client.BedrockAIGenerationClient;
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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 온보딩 API 통합 테스트: 실제 Controller(보안 필터 포함) → Service → Bedrock 클라이언트(실제) → 저장소 → DB.
 * AWS 경계(BedrockFlowClient, BedrockClaudeClient)만 가짜다. 실제 AWS를 호출하지 않는다.
 * 기본은 H2(PostgreSQL 모드)이고, 환경변수로 데이터소스를 바꾸면 로컬 PostgreSQL(Flyway 적용)에서 같은 테스트를 돌린다.
 */
@SpringBootTest(properties = {
        "ai.provider=bedrock",
        "ai.bedrock.region=ap-northeast-2",
        "ai.bedrock.model-id=test-model-not-called",
        "ai.bedrock.flow.onboarding.enabled=true",
        "ai.bedrock.flow.onboarding.flow-id=S8JF912AN0",
        "ai.bedrock.flow.onboarding.alias-id=QFWY1QE7YP",
        // 운영 application.yml과 같은 JSON·OSIV 설정 (테스트용 application.yml이 운영 설정을 가리므로 명시)
        "spring.jackson.property-naming-strategy=SNAKE_CASE",
        "spring.jackson.default-property-inclusion=non_null",
        "spring.jpa.open-in-view=false",
        "spring.datasource.url=${ONBOARDING_IT_DATASOURCE_URL:jdbc:h2:mem:onboarding_it;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}"
})
@AutoConfigureMockMvc
@DisplayName("온보딩 API 통합 테스트 (Controller → Service → DB)")
class OnboardingApiIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SENTENCE = "나는 순서를 정리하고 규칙을 설명하기 좋아하는 사람이다.";
    private static final String STRENGTH = "처음 해보는 일도 순서를 먼저 정리해 보고 시작하는 편이다";
    private static final String BODY = """
            {"my_one_sentence":"나는 순서를 정리하고 시작하는 사람이다",
             "self_strength":"%s",
             "others_feedback":"동아리 친구들이 회의 내용을 깔끔하게 정리해 준다고 말해 준다",
             "favorite_thing":"보드게임 규칙을 익혀서 친구들에게 설명하는 것"}
            """.formatted(STRENGTH);
    private static final String EVIDENCE =
            "\"evidence\":{\"self_strength\":\"순서 정리\",\"others_feedback\":\"회의 정리\",\"self_interest\":\"규칙 설명\"}";

    @Autowired private MockMvc mockMvc;
    @Autowired private JpaUserRepository users;
    @Autowired private MirrorMonsterJpaRepository monsters;
    @Autowired private BedrockAIGenerationClient onboardingAi;
    @Autowired private DataSource dataSource;

    @MockitoBean private BedrockFlowClient bedrockFlowClient;
    @MockitoBean private BedrockClaudeClient bedrockClaudeClient;

    private JdbcTemplate jdbc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final List<String> aiCallStates = new CopyOnWriteArrayList<>();
    private UUID userA;
    private UUID userB;

    @BeforeEach
    void setUp() throws Exception {
        jdbc = new JdbcTemplate(dataSource);
        ReflectionTestUtils.setField(onboardingAi, "onboardingFlowEnabled", true);
        if (monsters.count() == 0) {
            // H2는 Flyway를 쓰지 않아 V25 카탈로그가 없다. PostgreSQL에서는 V25 시드를 그대로 쓴다
            monsters.save(MirrorMonsterEntity.fromDomain(MirrorMonster.builder()
                    .monsterCode(MonsterCode.PROCRASTINATION).monsterDescription("미루기")
                    .stageTitles(Map.of("1", "칭호")).category(MonsterCategory.COGNITIVE)
                    .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                    .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                    .conditionType(ConditionType.PATTERN_COUNT)
                    .conditionValue(Map.of("tags", List.of("PROCRASTINATION"), "min_count", 1))
                    .build()));
        }
        userA = newUser();
        userB = newUser();
        flowReturns(flowResponse("PASS", SENTENCE));
        // 코그니 패턴 분석과 말투 추측은 Claude 직접 호출이다
        given(bedrockClaudeClient.invoke(anyString(), anyInt())).willAnswer(invocation -> {
            recordAiCall("claude");
            String prompt = invocation.getArgument(0);
            return prompt.contains("speech_level")
                    ? "{\"speech_level\":\"POLITE_CASUAL\",\"feedback_style\":\"EVIDENCE_BASED\"}"
                    : "{\"detections\":[]}";
        });
    }

    @AfterEach
    void cleanUp() {
        ReflectionTestUtils.setField(onboardingAi, "onboardingFlowEnabled", true);
        for (UUID id : createdUsers) {
            for (String table : List.of("user_monsters", "accuracy_logs", "user_profiles", "users")) {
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

    // AI 호출 시점의 상태: 트랜잭션 여부, 이 스레드에 묶인 자원(커넥션 등) 수, 풀 전체의 사용 중 커넥션 수
    private void recordAiCall(String kind) {
        aiCallStates.add(kind + "(tx=" + TransactionSynchronizationManager.isActualTransactionActive()
                + ",bound=" + TransactionSynchronizationManager.getResourceMap().size()
                + ",active=" + activeConnections() + ")");
    }

    private int activeConnections() {
        try {
            return dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections();
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonNode flowResponse(String validation, String sentence) throws Exception {
        String output = "{\"first_sentence\":\"%s\",\"status\":\"INITIAL_HYPOTHESIS\",\"confidence\":0.28,%s}"
                .formatted(sentence, EVIDENCE);
        return MAPPER.readTree("{\"validation\":\"%s\",\"errors\":[],\"final_output\":%s,\"corrected_output\":%s}"
                .formatted(validation, output, validation.equals("FAIL") ? output : "null"));
    }

    private void flowReturns(JsonNode response) {
        willAnswer(invocation -> {
            recordAiCall("flow");
            return response;
        }).given(bedrockFlowClient).invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any());
    }

    private MvcResult submit(UUID userId) throws Exception {
        return mockMvc.perform(post("/v1/onboarding").with(user(new CustomUserDetails(userId, "USER")))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andReturn();
    }

    private MvcResult result(UUID userId) throws Exception {
        return mockMvc.perform(get("/v1/onboarding/result").with(user(new CustomUserDetails(userId, "USER"))))
                .andReturn();
    }

    private static JsonNode json(MvcResult result) throws Exception {
        return MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String storedSentence(UUID userId) {
        return jdbc.queryForObject("SELECT ai_first_sentence FROM user_profiles WHERE user_id = ?", String.class, userId);
    }

    @Test
    @DisplayName("제출 → 저장 → 조회: 응답 형식(accuracy_percent, ai_first_sentence, first_cogni)과 DB 행이 일치하고, AI 호출 3번 모두 트랜잭션·커넥션 점유가 없다")
    void submitStoresAndReturnsResult() throws Exception {
        MvcResult submitted = submit(userA);

        assertThat(submitted.getResponse().getStatus()).isEqualTo(200);
        JsonNode body = json(submitted);
        assertThat(body.path("accuracy_percent").asInt()).isEqualTo(12);
        assertThat(body.path("ai_first_sentence").asText()).isEqualTo(SENTENCE);
        assertThat(body.path("first_cogni").isObject()).isTrue();
        assertThat(storedSentence(userA)).isEqualTo(SENTENCE);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM accuracy_logs WHERE user_id = ?", Integer.class, userA))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_monsters WHERE user_id = ?", Integer.class, userA))
                .isEqualTo(1);

        JsonNode fetched = json(result(userA));
        assertThat(fetched.path("ai_first_sentence").asText()).isEqualTo(SENTENCE);
        assertThat(fetched.path("first_cogni").path("monster_code").asText())
                .isEqualTo(body.path("first_cogni").path("monster_code").asText());

        assertThat(aiCallStates).hasSize(3).allMatch(state -> state.endsWith("(tx=false,bound=0,active=0)"));
        assertThat(activeConnections()).isZero();
    }

    @Test
    @DisplayName("실제 Flow 응답(```json 코드블록, 계약 위반 문장)은 저장하지 않고 기존 대체 문장으로 저장한다 (200)")
    void realFlowResponseFallsBackByContract() throws Exception {
        String raw;
        try (InputStream in = getClass().getResourceAsStream("/bedrock-flow/onboarding-v3-pass-fenced.txt")) {
            raw = new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        }
        Matcher fenced = Pattern.compile("\\A```(?:json)?\\s*\\R(.*?)\\R?```\\z", Pattern.DOTALL).matcher(raw);
        assertThat(fenced.matches()).isTrue(); // 코드블록 벗기기는 BedrockFlowClient 단위 테스트가 확인한다
        flowReturns(MAPPER.readTree(fenced.group(1)));

        MvcResult submitted = submit(userA);

        assertThat(submitted.getResponse().getStatus()).isEqualTo(200);
        // 강점(33자)을 인용하면 50자를 넘으므로 자르지 않고 고정 대체 문장을 쓴다
        assertThat(json(submitted).path("ai_first_sentence").asText()).isEqualTo(FirstSentencePolicy.DEFAULT_SENTENCE);
        assertThat(storedSentence(userA)).isEqualTo(FirstSentencePolicy.DEFAULT_SENTENCE);
    }

    @Test
    @DisplayName("Flow 호출이 실패해도 온보딩은 저장되고(대체 문장), FAIL+corrected_output이 계약을 지키면 수정 문장을 저장한다")
    void flowFailureAndCorrectedPaths() throws Exception {
        willAnswer(invocation -> {
            throw new IllegalStateException("Bedrock Flow invocation timed out after 90s");
        }).given(bedrockFlowClient).invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any());
        assertThat(json(submit(userA)).path("ai_first_sentence").asText())
                .isEqualTo(FirstSentencePolicy.DEFAULT_SENTENCE);

        flowReturns(flowResponse("FAIL", "나는 회의 내용을 깔끔하게 정리하는 사람이다."));
        assertThat(json(submit(userB)).path("ai_first_sentence").asText()).isEqualTo("나는 회의 내용을 깔끔하게 정리하는 사람이다.");
        assertThat(storedSentence(userB)).isEqualTo("나는 회의 내용을 깔끔하게 정리하는 사람이다.");
    }

    @Test
    @DisplayName("Flow가 꺼져 있으면(기본 설정) Flow를 부르지 않고 기존 프롬프트(Claude 직접 호출)로 생성한다")
    void flowDisabled_usesDirectPrompt() throws Exception {
        ReflectionTestUtils.setField(onboardingAi, "onboardingFlowEnabled", false);
        willAnswer(invocation -> {
            String prompt = invocation.getArgument(0);
            if (prompt.contains("speech_level")) return "{\"speech_level\":\"PLAIN\",\"feedback_style\":\"FRANK\"}";
            if (prompt.contains("나는 ___한 사람이다")) return "나는 순서를 정리해 설명하는 사람이다.";
            return "{\"detections\":[]}";
        }).given(bedrockClaudeClient).invoke(anyString(), anyInt());

        assertThat(json(submit(userA)).path("ai_first_sentence").asText()).isEqualTo("나는 순서를 정리해 설명하는 사람이다.");
        verify(bedrockFlowClient, never()).invoke(any(), any(), any());
    }

    @Test
    @DisplayName("이미 제출한 사용자가 다시 제출하면 409 ONBOARDING_ALREADY_SUBMITTED이고 저장된 결과는 바뀌지 않는다")
    void duplicateSubmitIsRejected() throws Exception {
        submit(userA);
        flowReturns(flowResponse("PASS", "나는 회의 내용을 깔끔하게 정리하는 사람이다."));

        MvcResult again = submit(userA);

        assertThat(again.getResponse().getStatus()).isEqualTo(409);
        assertThat(json(again).path("code").asText()).isEqualTo("ONBOARDING_ALREADY_SUBMITTED");
        assertThat(storedSentence(userA)).isEqualTo(SENTENCE);
    }

    @Test
    @DisplayName("같은 사용자가 동시에 두 번 제출해도(둘 다 중복 확인을 통과해 AI 대기) 저장 경쟁에서 유일 제약이 하나만 남기고 다른 요청은 409")
    void concurrentSubmitKeepsSingleProfile() throws Exception {
        // 두 요청이 모두 AI(Flow) 단계에 들어와야 풀린다. 들어왔다는 것은 둘 다 중복 확인(1단계)을 통과했다는 뜻이므로,
        // 이후의 409는 1단계가 아니라 저장 경쟁(user_profiles.user_id 유일 제약)에서만 나올 수 있다
        CountDownLatch bothWaitingOnAi = new CountDownLatch(2);
        List<Boolean> metAtAi = new CopyOnWriteArrayList<>();
        willAnswer(invocation -> {
            bothWaitingOnAi.countDown();
            metAtAi.add(bothWaitingOnAi.await(10, TimeUnit.SECONDS));
            return flowResponse("PASS", SENTENCE);
        }).given(bedrockFlowClient).invoke(eq("S8JF912AN0"), eq("QFWY1QE7YP"), any());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<MvcResult> first = executor.submit(() -> submit(userA));
            Future<MvcResult> second = executor.submit(() -> submit(userA));
            List<Integer> statuses = List.of(first.get(30, TimeUnit.SECONDS).getResponse().getStatus(),
                    second.get(30, TimeUnit.SECONDS).getResponse().getStatus());
            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        } finally {
            executor.shutdownNow();
        }
        // 한 요청이 AI에 오지 못했거나(1단계 409) 기다리다 시간이 다 됐으면 저장 경쟁을 검증하지 못한 것이므로 실패로 본다
        assertThat(metAtAi).as("두 요청이 모두 중복 확인을 통과해 AI 단계에서 만났는지").containsExactly(true, true);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_profiles WHERE user_id = ?", Integer.class, userA))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM accuracy_logs WHERE user_id = ?", Integer.class, userA))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("사용자별 격리: A의 결과는 B에게 보이지 않고(404 ONBOARDING_NOT_FOUND), B의 제출은 B의 행만 만든다")
    void resultsAreIsolatedPerUser() throws Exception {
        submit(userA);

        MvcResult bBefore = result(userB);
        assertThat(bBefore.getResponse().getStatus()).isEqualTo(404);
        assertThat(json(bBefore).path("code").asText()).isEqualTo("ONBOARDING_NOT_FOUND");

        flowReturns(flowResponse("PASS", "나는 회의 내용을 깔끔하게 정리하는 사람이다."));
        submit(userB);
        assertThat(json(result(userA)).path("ai_first_sentence").asText()).isEqualTo(SENTENCE);
        assertThat(json(result(userB)).path("ai_first_sentence").asText()).isEqualTo("나는 회의 내용을 깔끔하게 정리하는 사람이다.");
    }

    @Test
    @DisplayName("인증 없이는 제출·조회 모두 거부되고 아무것도 저장되지 않는다")
    void unauthenticatedRequestsAreRejected() throws Exception {
        int postStatus = mockMvc.perform(post("/v1/onboarding").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andReturn().getResponse().getStatus();
        int getStatus = mockMvc.perform(get("/v1/onboarding/result")).andReturn().getResponse().getStatus();

        assertThat(postStatus).isIn(401, 403);
        assertThat(getStatus).isIn(401, 403);
        verify(bedrockFlowClient, never()).invoke(any(), any(), any());
    }

    @Test
    @DisplayName("필수 항목이 없으면 400이고 AI를 부르지 않는다")
    void missingFieldIsBadRequest() throws Exception {
        MvcResult response = mockMvc.perform(post("/v1/onboarding").with(user(new CustomUserDetails(userA, "USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"my_one_sentence\":\"나는 순서를 정리하고 시작하는 사람이다\",\"others_feedback\":\"정리\",\"favorite_thing\":\"설명\"}"))
                .andReturn();

        assertThat(response.getResponse().getStatus()).isEqualTo(400);
        verify(bedrockFlowClient, never()).invoke(any(), any(), any());
    }
}
