package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.UserUseCase;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.presentation.dto.base.UserDto;
import com.example.metame_backend.domain.user.presentation.dto.response.AccountResponse;
import com.example.metame_backend.domain.user.presentation.dto.response.CurrentAccuracyResponse;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = UserController.class)
@DisplayName("UserController 단위 테스트")
class UserControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean UserUseCase userUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();
    private final CustomUserDetails testUser = new CustomUserDetails(testUserId, "USER");

    private AccountResponse mockAccountResponse() {
        return AccountResponse.of(new UserDto(
                testUserId, "test@example.com", "메타미123456", UserRole.USER.name(),
                LocalDate.of(1995, 1, 1), "FREE", LocalDateTime.now()));
    }

    @Nested
    @DisplayName("GET /v1/users/me/account")
    class GetMyAccount {

        @Test
        @DisplayName("내 계정 정보를 조회할 수 있다")
        void success() throws Exception {
            given(userUseCase.getMyAccount(testUserId)).willReturn(mockAccountResponse());

            mockMvc.perform(get("/v1/users/me/account").with(user(testUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.user.email").value("test@example.com"));
        }

        @Test
        @DisplayName("인증 없이 요청하면 401을 반환한다")
        void noAuth_returns401() throws Exception {
            mockMvc.perform(get("/v1/users/me/account"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("PATCH /v1/users/me/account")
    class UpdateMyAccount {

        @Test
        @DisplayName("이메일을 변경할 수 있다")
        void success() throws Exception {
            given(userUseCase.updateMyAccount(any(), any())).willReturn(mockAccountResponse());

            mockMvc.perform(patch("/v1/users/me/account")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"new@example.com\"}")
                            .with(user(testUser)))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("이미 사용 중인 이메일이면 409를 반환한다")
        void duplicateEmail_returns409() throws Exception {
            given(userUseCase.updateMyAccount(any(), any()))
                    .willThrow(new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS));

            mockMvc.perform(patch("/v1/users/me/account")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"taken@example.com\"}")
                            .with(user(testUser)))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    @DisplayName("DELETE /v1/users/me/account")
    class DeleteMyAccount {

        @Test
        @DisplayName("회원 탈퇴 시 200을 반환한다")
        void success() throws Exception {
            willDoNothing().given(userUseCase).deleteMyAccount(any(), any(), anyBoolean());

            mockMvc.perform(delete("/v1/users/me/account")
                            .header("Authorization", "Bearer token")
                            .with(user(testUser)))
                    .andExpect(status().isOk());

            verify(userUseCase).deleteMyAccount(eq(testUserId), any(), eq(false));
        }

        @Test
        @DisplayName("fast_delete=true로 요청하면 빠른 삭제로 처리된다")
        void fastDelete_passesTrueToUseCase() throws Exception {
            willDoNothing().given(userUseCase).deleteMyAccount(any(), any(), anyBoolean());

            mockMvc.perform(delete("/v1/users/me/account")
                            .queryParam("fast_delete", "true")
                            .header("Authorization", "Bearer token")
                            .with(user(testUser)))
                    .andExpect(status().isOk());

            verify(userUseCase).deleteMyAccount(eq(testUserId), any(), eq(true));
        }
    }

    @Nested
    @DisplayName("GET /v1/users/me/accuracy")
    class GetMyAccuracy {

        @Test
        @DisplayName("현재 정확도를 조회할 수 있다")
        void success() throws Exception {
            given(userUseCase.getMyAccuracy(testUserId))
                    .willReturn(CurrentAccuracyResponse.of(java.math.BigDecimal.valueOf(45), null));

            mockMvc.perform(get("/v1/users/me/accuracy").with(user(testUser)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accuracy_percent").value(45));
        }
    }

    @Nested
    @DisplayName("PATCH /v1/users/me/notification-settings")
    class UpdateMyNotificationSettings {

        @Test
        @DisplayName("유효한 IANA timezone이면 200을 반환한다")
        void validTimezone_returns200() throws Exception {
            given(userUseCase.updateMyNotificationSettings(any(), any())).willReturn(
                    new com.example.metame_backend.domain.user.presentation.dto.base.NotificationSettingDto(
                            true, java.time.LocalTime.of(21, 0), "Asia/Seoul", false));

            mockMvc.perform(patch("/v1/users/me/notification-settings")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"push_enabled":true,"daily_question_time":"21:00","timezone":"Asia/Seoul","marketing_consent":false}
                                    """)
                            .with(user(testUser)))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("유효하지 않은 timezone이면 400을 반환한다")
        void invalidTimezone_returns400() throws Exception {
            mockMvc.perform(patch("/v1/users/me/notification-settings")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"push_enabled":true,"daily_question_time":"21:00","timezone":"Mars/Olympus","marketing_consent":false}
                                    """)
                            .with(user(testUser)))
                    .andExpect(status().isBadRequest());
        }
    }

}
