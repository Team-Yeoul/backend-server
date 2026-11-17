package com.example.metame_backend.domain.dictionary.presentation.controller;

import com.example.metame_backend.domain.dictionary.application.port.in.DictionaryUseCase;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.MonsterListResponse;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.UserMonsterListResponse;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.MonsterRarity;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.dto.PageInfo;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "metame.cors.allowed-origin-patterns=http://localhost:3000",
        "spring.jackson.property-naming-strategy=SNAKE_CASE",
        "spring.jackson.default-property-inclusion=non_null"
})
@WebMvcTest(controllers = DictionaryController.class)
@DisplayName("DictionaryController 단위 테스트")
class DictionaryControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DictionaryUseCase dictionaryUseCase;
    @MockitoBean
    private JwtProvider jwtProvider;
    @MockitoBean
    private StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();

    private MirrorMonster mockMonster() {
        return MirrorMonster.builder()
                .monsterId(UUID.randomUUID())
                .monsterCode(MonsterCode.EXTERNAL_BLAME)
                .monsterDescription("상황 원인을 외부 요인에만 돌리는 패턴입니다")
                .category(MonsterCategory.COGNITIVE)
                .awarenessLevel((short) 1)
                .activeness((short) 1)
                .universality((short) 1)
                .maturity((short) 1)
                .baseRarityScore((short) 10)
                .baseRarity(MonsterRarity.COMMON)
                .conditionType(ConditionType.PATTERN_COUNT)
                .conditionValue(Map.of("tags", List.of("EXTERNAL_BLAME"), "min_count", 1))
                .build();
    }

    @Nested
    @DisplayName("GET /v1/mirror-monsters")
    class ListMirrorMonsters {

        @Test
        @DisplayName("정상 조회 시 200과 목록을 반환한다")
        void success() throws Exception {
            PageInfo pageInfo = new PageInfo(1, 1, 1, 20);
            MonsterListResponse response = new MonsterListResponse(
                    pageInfo, 1, List.of(com.example.metame_backend.domain.objective.presentation.dto.base.MirrorMonsterDto.from(mockMonster())));
            given(dictionaryUseCase.listMirrorMonsters(any(Integer.class), any(Integer.class))).willReturn(response);

            mockMvc.perform(get("/v1/mirror-monsters")
                            .param("page", "1").param("size", "20")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total_count").value(1))
                    .andExpect(jsonPath("$.monsters[0].monster_code").value("EXTERNAL_BLAME"));
        }

        @Test
        @DisplayName("인증이 없으면 401을 반환한다")
        void unauthenticated_returnsUnauthorized() throws Exception {
            mockMvc.perform(get("/v1/mirror-monsters"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("GET /v1/users/me/monsters")
    class ListMyMonsters {

        @Test
        @DisplayName("정상 조회 시 200과 컬렉션을 반환한다")
        void success() throws Exception {
            UserMonsterListResponse response = new UserMonsterListResponse(
                    new PageInfo(1, 1, 0, 20), 0, List.of());
            given(dictionaryUseCase.listMyMonsters(any(), any(Integer.class), any(Integer.class), any(), any()))
                    .willReturn(response);

            mockMvc.perform(get("/v1/users/me/monsters").with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page_info.total_elements").value(0))
                    .andExpect(jsonPath("$.total_count").value(0));
        }

        @Test
        @DisplayName("인증이 없으면 401을 반환한다")
        void unauthenticated_returnsUnauthorized() throws Exception {
            mockMvc.perform(get("/v1/users/me/monsters"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
