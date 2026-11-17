package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.NicknameUseCase;
import com.example.metame_backend.domain.user.presentation.dto.base.NicknameDto;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameListResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.NicknameResponse;
import com.example.metame_backend.global.dto.PageInfo;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.example.metame_backend.global.config.SecurityConfig;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = NicknameController.class)
@DisplayName("NicknameController 단위 테스트")
class NicknameControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean NicknameUseCase nicknameUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();
    private final UUID targetUserId = UUID.randomUUID();
    private final CustomUserDetails testUser = new CustomUserDetails(testUserId, "USER");

    @Nested
    @DisplayName("POST /v1/users/{userId}/nicknames")
    class CreateNickname {

        @Test
        @DisplayName("OTHERS 타입 별명을 생성하면 201을 반환한다")
        void success() throws Exception {
            UUID monsterId = UUID.randomUUID();
            NicknameDto dto = new NicknameDto(UUID.randomUUID(), targetUserId,
                    "OTHERS", monsterId, "항상 먼저 실행합니다", testUserId, null);
            given(nicknameUseCase.createNickname(eq(targetUserId), eq(testUserId), any()))
                    .willReturn(NicknameResponse.of(dto));

            mockMvc.perform(post("/v1/users/{userId}/nicknames", targetUserId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nickname_type\":\"OTHERS\",\"monster_id\":\"" + monsterId + "\",\"reason\":\"항상 먼저 실행합니다\"}")
                            .with(user(testUser)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.nickname.monster_id").value(monsterId.toString()));
        }

        @Test
        @DisplayName("존재하지 않는 대상 사용자면 404를 반환한다")
        void targetNotFound_returns404() throws Exception {
            given(nicknameUseCase.createNickname(any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.USER_NOT_FOUND));

            mockMvc.perform(post("/v1/users/{userId}/nicknames", UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nickname_type\":\"OTHERS\",\"monster_id\":\"" + UUID.randomUUID() + "\",\"reason\":\"이유\"}")
                            .with(user(testUser)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("AI 타입 별명을 API로 생성하면 403을 반환한다")
        void aiType_returns403() throws Exception {
            given(nicknameUseCase.createNickname(any(), any(), any()))
                    .willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            mockMvc.perform(post("/v1/users/{userId}/nicknames", targetUserId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nickname_type\":\"AI\",\"monster_id\":\"" + UUID.randomUUID() + "\",\"reason\":\"이유\"}")
                            .with(user(testUser)))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /v1/users/me/nicknames")
    class GetMyNicknames {

        @Test
        @DisplayName("내 별명 목록을 페이징 조회할 수 있다")
        void success() throws Exception {
            UUID monsterId = UUID.randomUUID();
            NicknameDto dto = new NicknameDto(UUID.randomUUID(), testUserId,
                    "SELF", monsterId, "이유", testUserId, null);
            given(nicknameUseCase.getNicknames(eq(testUserId), any(), eq(1), eq(20)))
                    .willReturn(new NicknameListResponse(
                            new PageInfo(1, 1, 1, 20), List.of(dto)));

            mockMvc.perform(get("/v1/users/me/nicknames").with(user(testUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nicknames[0].monster_id").value(monsterId.toString()));
        }
    }
}
