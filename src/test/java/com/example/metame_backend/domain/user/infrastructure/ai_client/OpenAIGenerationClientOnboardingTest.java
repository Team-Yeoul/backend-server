package com.example.metame_backend.domain.user.infrastructure.ai_client;

import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.domain.objective.support.FakeMirrorMonsterRepository;
import com.example.metame_backend.domain.objective.support.FakeUserMonsterRepository;
import com.example.metame_backend.domain.user.application.port.out.AIGenerationPort.FirstSentenceInput;
import com.example.metame_backend.domain.user.application.service.OnboardingService;
import com.example.metame_backend.domain.user.domain.User;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.presentation.dto.request.OnboardingRequest;
import com.example.metame_backend.domain.user.support.FakeAccuracyLogRepository;
import com.example.metame_backend.domain.user.support.FakeUserProfileRepository;
import com.example.metame_backend.domain.user.support.FakeUserRepository;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 기존 OpenAI 경로 회귀 테스트(ai.provider=openai). 네트워크 없이 WebClient의 교환 함수만 바꿔 OpenAI 응답을 흉내 낸다.
 * OpenAI 클라이언트 코드는 바꾸지 않았고, 서비스의 첫 문장 계약 검증이 기존 정상 출력을 그대로 통과시키는지 본다.
 */
@DisplayName("OpenAI 온보딩 경로 회귀")
class OpenAIGenerationClientOnboardingTest {

    private static final String STRENGTH = "새로운 것을 빨리 이해합니다";
    private static final String FALLBACK = "나는 '새로운 것을 빨리 이해합니다'를 강점으로 꼽은 사람이다.";
    private final List<ClientRequest> requests = new ArrayList<>();
    private OpenAIGenerationClient client;
    private OnboardingService service;
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        client = new OpenAIGenerationClient("test-key-not-real", "gpt-4o-mini");
        FakeUserRepository users = new FakeUserRepository();
        users.save(User.builder().userId(userId).email(userId + "@example.invalid").passwordHash("hash")
                .role(UserRole.USER).birthDate(LocalDate.of(2000, 1, 1)).build());
        FakeMirrorMonsterRepository monsters = new FakeMirrorMonsterRepository();
        monsters.save(MirrorMonster.builder()
                .monsterCode(MonsterCode.PROCRASTINATION).monsterDescription("미루기")
                .stageTitles(Map.of("1", "칭호")).category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1).activeness((short) 0).universality((short) 2).maturity((short) 0)
                .baseRarityScore((short) 1).baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of("PROCRASTINATION"), "min_count", 1))
                .build());
        service = new OnboardingService(users, new FakeUserProfileRepository(), new FakeAccuracyLogRepository(), client,
                monsters, new FakeUserMonsterRepository(monsters), TransactionOperations.withoutTransaction());
    }

    // 첫 번째 호출(첫 문장)과 두 번째 호출(코그니 패턴)에 차례로 응답한다
    private void openAiReplies(String... contents) {
        List<String> queue = new ArrayList<>(List.of(contents));
        WebClient fake = WebClient.builder().exchangeFunction(request -> {
            requests.add(request);
            String content = queue.isEmpty() ? "[]" : queue.remove(0);
            String body = """
                    {"id":"x","object":"chat.completion","created":0,"model":"gpt-4o-mini",
                     "choices":[{"index":0,"message":{"role":"assistant","content":%s},"finish_reason":"stop"}]}
                    """.formatted(com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.textNode(content));
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE).body(body).build());
        }).build();
        ReflectionTestUtils.setField(client, "webClient", fake);
    }

    private OnboardingRequest request() {
        return new OnboardingRequest("나는 몰입할 때 가장 나다운 사람입니다", STRENGTH, "설명을 잘한다는 말을 들어요",
                "프로그래밍과 문제 해결", null);
    }

    @Test
    @DisplayName("클라이언트는 OpenAI 응답 문장을 앞뒤 공백만 정리해 그대로 돌려준다 (기존 동작)")
    void clientReturnsTrimmedContent() {
        openAiReplies("  나는 문제를 구조화하며 성장하는 사람이다.  ");

        String sentence = client.generateFirstSentence(new FirstSentenceInput("입력", null, null, null));

        assertThat(sentence).isEqualTo("나는 문제를 구조화하며 성장하는 사람이다.");
        assertThat(requests).singleElement().satisfies(request ->
                assertThat(request.method().name()).isEqualTo("POST"));
    }

    @Test
    @DisplayName("기존 형식의 정상 OpenAI 문장은 계약 검증을 통과해 그대로 저장된다 (회귀 없음)")
    void conformingOpenAiSentenceIsSavedUnchanged() {
        openAiReplies("나는 새로운 것을 빨리 이해하고 설명하는 사람이다.", "[]");

        assertThat(service.submitOnboarding(userId, request()).aiFirstSentence())
                .isEqualTo("나는 새로운 것을 빨리 이해하고 설명하는 사람이다.");
        assertThat(service.getOnboardingResult(userId).aiFirstSentence())
                .isEqualTo("나는 새로운 것을 빨리 이해하고 설명하는 사람이다.");
    }

    @Test
    @DisplayName("OpenAI가 입력에 없는 능력을 단정하면(\"타고난 천재\") 저장하지 않고 기존 대체 문장을 쓴다")
    void unsupportedClaimFallsBack() {
        openAiReplies("나는 타고난 코딩 천재인 사람이다.", "[]");

        assertThat(service.submitOnboarding(userId, request()).aiFirstSentence())
                .isEqualTo(FALLBACK);
    }

    @Test
    @DisplayName("OpenAI 호출이 실패하면 클라이언트는 EXTERNAL_LLM_FAILED를 던지고, 서비스는 기존 대체 문장으로 저장한다")
    void openAiFailureUsesFallback() {
        ReflectionTestUtils.setField(client, "webClient", WebClient.builder().exchangeFunction(request ->
                Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build())).build());

        assertThatThrownBy(() -> client.generateFirstSentence(new FirstSentenceInput("입력", null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_LLM_FAILED));
        assertThat(service.submitOnboarding(userId, request()).aiFirstSentence())
                .isEqualTo(FALLBACK);
    }
}
