package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.DailyRecordUseCase;
import com.example.metame_backend.domain.diary.presentation.dto.base.DailyRecordDto;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordDetailResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.DailyRecordListResponse;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = DailyRecordController.class)
@DisplayName("DailyRecordController 단위 테스트")
class DailyRecordControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    private static final String BASE_URL = "/v1/daily-records";

    @Autowired MockMvc mockMvc;

    @MockitoBean DailyRecordUseCase dailyRecordUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();

    private DailyRecordDetailResponse mockDetailResponse(UUID recordId) {
        DailyRecordDto recordDto = new DailyRecordDto(
                recordId, testUserId, LocalDateTime.now(), java.time.LocalDate.now());
        return new DailyRecordDetailResponse(recordDto, List.of(), List.of());
    }

    private DailyRecordListResponse mockListResponse() {
        DailyRecordDto recordDto = new DailyRecordDto(
                UUID.randomUUID(), testUserId, LocalDateTime.now(), java.time.LocalDate.now());
        PageInfo pageInfo = new PageInfo(1, 1, 1, 20);
        return new DailyRecordListResponse(pageInfo, List.of(recordDto));
    }

    @Nested
    @DisplayName("POST /v1/daily-records")
    class CreateDailyRecord {

        @Test
        @DisplayName("정상 요청 시 201과 생성된 기록을 반환한다")
        void success() throws Exception {
            UUID recordId = UUID.randomUUID();
            given(dailyRecordUseCase.createDailyRecord(eq(testUserId), any()))
                    .willReturn(mockDetailResponse(recordId));

            mockMvc.perform(post(BASE_URL)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"answer_type\":\"TEXT\",\"user_answer\":\"오늘의 답변\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.record.record_id").value(recordId.toString()))
                    .andExpect(jsonPath("$.record.user_id").value(testUserId.toString()))
                    .andExpect(jsonPath("$.record.recorded_at").exists())
                    .andExpect(jsonPath("$.record.recorded_date").exists());
        }

        @Test
        @DisplayName("오늘 기록이 이미 존재하면 409를 반환한다")
        void alreadyExists_returns409() throws Exception {
            given(dailyRecordUseCase.createDailyRecord(eq(testUserId), any()))
                    .willThrow(new BusinessException(ErrorCode.DIARY_RECORD_ALREADY_EXISTS));

            mockMvc.perform(post(BASE_URL)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"answer_type\":\"TEXT\",\"user_answer\":\"오늘의 답변\"}"))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("GET /v1/daily-records")
    class ListDailyRecords {

        @Test
        @DisplayName("정상 요청 시 200과 페이징된 목록을 반환한다")
        void success() throws Exception {
            given(dailyRecordUseCase.listDailyRecords(eq(testUserId), eq(1), eq(20), any(), any()))
                    .willReturn(mockListResponse());

            mockMvc.perform(get(BASE_URL)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.page_info.total_elements").value(1))
                    .andExpect(jsonPath("$.records[0].user_id").value(testUserId.toString()));
        }
    }

    @Nested
    @DisplayName("GET /v1/daily-records/{recordId}")
    class GetDailyRecord {

        @Test
        @DisplayName("정상 요청 시 200과 기록 상세를 반환한다")
        void success() throws Exception {
            UUID recordId = UUID.randomUUID();
            given(dailyRecordUseCase.getDailyRecord(testUserId, recordId))
                    .willReturn(mockDetailResponse(recordId));

            mockMvc.perform(get(BASE_URL + "/{recordId}", recordId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.record.record_id").value(recordId.toString()));
        }

        @Test
        @DisplayName("존재하지 않는 기록이면 404를 반환한다")
        void notFound_returns404() throws Exception {
            UUID recordId = UUID.randomUUID();
            given(dailyRecordUseCase.getDailyRecord(testUserId, recordId))
                    .willThrow(new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));

            mockMvc.perform(get(BASE_URL + "/{recordId}", recordId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("다른 사용자의 기록에 접근하면 403을 반환한다 (IDOR 방지)")
        void otherUsersRecord_returns403() throws Exception {
            UUID recordId = UUID.randomUUID();
            given(dailyRecordUseCase.getDailyRecord(testUserId, recordId))
                    .willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            mockMvc.perform(get(BASE_URL + "/{recordId}", recordId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("PATCH /v1/daily-records/{recordId}")
    class UpdateDailyRecord {

        @Test
        @DisplayName("정상 요청 시 200과 수정된 기록을 반환한다")
        void success() throws Exception {
            UUID recordId = UUID.randomUUID();
            given(dailyRecordUseCase.updateDailyRecord(eq(testUserId), eq(recordId), any()))
                    .willReturn(mockDetailResponse(recordId));

            mockMvc.perform(patch(BASE_URL + "/{recordId}", recordId)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"user_answer\":\"수정된 답변\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.record.record_id").value(recordId.toString()));
        }

        @Test
        @DisplayName("다른 사용자의 기록을 수정하려 하면 403을 반환한다 (IDOR 방지)")
        void otherUsersRecord_returns403() throws Exception {
            UUID recordId = UUID.randomUUID();
            given(dailyRecordUseCase.updateDailyRecord(eq(testUserId), eq(recordId), any()))
                    .willThrow(new BusinessException(ErrorCode.FORBIDDEN));

            mockMvc.perform(patch(BASE_URL + "/{recordId}", recordId)
                            .with(user(new CustomUserDetails(testUserId, "USER")))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"user_answer\":\"수정된 답변\"}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("DELETE /v1/daily-records/{recordId}")
    class DeleteDailyRecord {

        @Test
        @DisplayName("정상 요청 시 200을 반환한다")
        void success() throws Exception {
            UUID recordId = UUID.randomUUID();
            willDoNothing().given(dailyRecordUseCase).deleteDailyRecord(testUserId, recordId);

            mockMvc.perform(delete(BASE_URL + "/{recordId}", recordId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("Success"));
        }

        @Test
        @DisplayName("다른 사용자의 기록을 삭제하려 하면 403을 반환한다 (IDOR 방지)")
        void otherUsersRecord_returns403() throws Exception {
            UUID recordId = UUID.randomUUID();
            willThrow(new BusinessException(ErrorCode.FORBIDDEN))
                    .given(dailyRecordUseCase).deleteDailyRecord(testUserId, recordId);

            mockMvc.perform(delete(BASE_URL + "/{recordId}", recordId)
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isForbidden());
        }
    }
}
