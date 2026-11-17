package com.example.metame_backend.domain.objective.presentation.controller;

import com.example.metame_backend.domain.objective.application.port.in.ObjectiveMirrorUseCase;
import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorListResponse;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorResponse;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.dto.PageInfo;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "metame.cors.allowed-origin-patterns=http://localhost:3000",
        "spring.jackson.property-naming-strategy=SNAKE_CASE",
        "spring.jackson.default-property-inclusion=non_null"
})
@WebMvcTest(controllers = ObjectiveMirrorController.class)
@DisplayName("ObjectiveMirrorController 단위 테스트")
class ObjectiveMirrorControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ObjectiveMirrorUseCase objectiveMirrorUseCase;
    @MockitoBean
    private JwtProvider jwtProvider;
    @MockitoBean
    private StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();

    private CustomUserDetails principal() {
        return new CustomUserDetails(testUserId, "USER");
    }

    private ObjectiveMirrorResponse mockResponse(UUID mirrorId) {
        ObjectiveMirror mirror = ObjectiveMirror.builder()
                .mirrorId(mirrorId)
                .userId(testUserId)
                .recordId(UUID.randomUUID())
                .originalEmotion("팀원 때문에 짜증났다")
                .objectiveFact("팀 프로젝트에서 피로감을 경험했습니다")
                .createdAt(LocalDateTime.now())
                .build();
        return ObjectiveMirrorResponse.of(mirror, List.of());
    }

    @Nested
    @DisplayName("POST /v1/objective-mirrors")
    class CreateObjectiveMirror {

        @Test
        @DisplayName("정상 요청 시 201과 미러를 반환한다")
        void success() throws Exception {
            UUID mirrorId = UUID.randomUUID();
            given(objectiveMirrorUseCase.createObjectiveMirror(any(), any())).willReturn(mockResponse(mirrorId));

            mockMvc.perform(post("/v1/objective-mirrors")
                            .with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"record_id": "%s", "original_emotion": "팀원 때문에 짜증났다"}
                                    """.formatted(UUID.randomUUID())))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.mirror.mirror_id").value(mirrorId.toString()));
        }

        @Test
        @DisplayName("record_id가 없으면 400을 반환한다")
        void missingRecordId_returnsBadRequest() throws Exception {
            mockMvc.perform(post("/v1/objective-mirrors")
                            .with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"original_emotion": "텍스트"}
                                    """))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("기록을 찾을 수 없으면 404를 반환한다")
        void recordNotFound_returnsNotFound() throws Exception {
            willThrow(new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND))
                    .given(objectiveMirrorUseCase).createObjectiveMirror(any(), any());

            mockMvc.perform(post("/v1/objective-mirrors")
                            .with(user(principal()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"record_id": "%s", "original_emotion": "텍스트"}
                                    """.formatted(UUID.randomUUID())))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("GET /v1/objective-mirrors/{mirrorId}")
    class GetObjectiveMirror {

        @Test
        @DisplayName("정상 조회 시 200과 미러를 반환한다")
        void success() throws Exception {
            UUID mirrorId = UUID.randomUUID();
            given(objectiveMirrorUseCase.getObjectiveMirror(any(), any())).willReturn(mockResponse(mirrorId));

            mockMvc.perform(get("/v1/objective-mirrors/{mirrorId}", mirrorId).with(user(principal())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.mirror.mirror_id").value(mirrorId.toString()));
        }

        @Test
        @DisplayName("다른 사용자의 미러면 403을 반환한다")
        void forbidden_returnsForbidden() throws Exception {
            willThrow(new BusinessException(ErrorCode.FORBIDDEN))
                    .given(objectiveMirrorUseCase).getObjectiveMirror(any(), any());

            mockMvc.perform(get("/v1/objective-mirrors/{mirrorId}", UUID.randomUUID()).with(user(principal())))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("GET /v1/objective-mirrors")
    class ListObjectiveMirrors {

        @Test
        @DisplayName("객관화 미러가 하나도 없으면 200과 빈 목록을 반환한다")
        void empty_returnsOkWithEmptyList() throws Exception {
            given(objectiveMirrorUseCase.listObjectiveMirrors(any(), anyInt(), anyInt()))
                    .willReturn(new ObjectiveMirrorListResponse(new PageInfo(1, 0, 0, 20), List.of()));

            mockMvc.perform(get("/v1/objective-mirrors").with(user(principal())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.mirrors").isArray())
                    .andExpect(jsonPath("$.mirrors").isEmpty())
                    .andExpect(jsonPath("$.page_info.total_elements").value(0));
        }

        @Test
        @DisplayName("정상 조회 시 200과 목록을 반환한다")
        void success() throws Exception {
            UUID mirrorId = UUID.randomUUID();
            given(objectiveMirrorUseCase.listObjectiveMirrors(any(), anyInt(), anyInt()))
                    .willReturn(new ObjectiveMirrorListResponse(new PageInfo(1, 1, 1, 20),
                            List.of(mockResponse(mirrorId).mirror())));

            mockMvc.perform(get("/v1/objective-mirrors").with(user(principal())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.mirrors[0].mirror_id").value(mirrorId.toString()));
        }
    }
}
