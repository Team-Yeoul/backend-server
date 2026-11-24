package com.example.metame_backend.domain.user.presentation.controller;

import com.example.metame_backend.domain.user.application.port.in.AuthUseCase;
import com.example.metame_backend.domain.user.domain.UserRole;
import com.example.metame_backend.domain.user.presentation.dto.response.AuthResponse;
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

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = AuthController.class)
@DisplayName("AuthController 단위 테스트")
class AuthControllerTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean AuthUseCase authUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID testUserId = UUID.randomUUID();

    private AuthResponse mockAuthResponse() {
        return AuthResponse.of("accessToken", "refreshToken", testUserId, UserRole.USER.name());
    }

    @Nested
    @DisplayName("POST /v1/auth/signup")
    class SignUp {

        @Test
        @DisplayName("정상 요청 시 201과 토큰을 반환한다")
        void success() throws Exception {
            given(authUseCase.signUp(any())).willReturn(mockAuthResponse());

            mockMvc.perform(post("/v1/auth/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"new@example.com\",\"password\":\"password123\",\"birth_date\":\"2000-01-01\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.access_token").value("accessToken"))
                    .andExpect(jsonPath("$.refresh_token").value("refreshToken"));
        }

        @Test
        @DisplayName("중복 이메일이면 409를 반환한다")
        void duplicateEmail_returns409() throws Exception {
            given(authUseCase.signUp(any()))
                    .willThrow(new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_EXISTS));

            mockMvc.perform(post("/v1/auth/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"dup@example.com\",\"password\":\"password123\",\"birth_date\":\"2000-01-01\"}"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("이메일 형식이 잘못되면 400을 반환한다")
        void invalidEmail_returns400() throws Exception {
            mockMvc.perform(post("/v1/auth/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"notAnEmail\",\"password\":\"password123\",\"birth_date\":\"2000-01-01\"}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("POST /v1/auth/login")
    class Login {

        @Test
        @DisplayName("정상 로그인 시 200과 토큰을 반환한다")
        void success() throws Exception {
            given(authUseCase.login(any())).willReturn(mockAuthResponse());

            mockMvc.perform(post("/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"test@example.com\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.access_token").value("accessToken"));
        }

        @Test
        @DisplayName("자격증명이 틀리면 401을 반환한다")
        void wrongCredentials_returns401() throws Exception {
            given(authUseCase.login(any()))
                    .willThrow(new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS));

            mockMvc.perform(post("/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"test@example.com\",\"password\":\"wrongPassword123\"}"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("POST /v1/auth/google/link")
    class GoogleLink {

        @Test
        @DisplayName("로그인 없이 호출할 수 있고, id_token과 비밀번호를 넘겨 200과 토큰을 반환한다")
        void success() throws Exception {
            given(authUseCase.linkGoogleWithPassword("idToken", "password123")).willReturn(mockAuthResponse());

            mockMvc.perform(post("/v1/auth/google/link")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"id_token\":\"idToken\",\"password\":\"password123\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.access_token").value("accessToken"));
        }

        @Test
        @DisplayName("비밀번호가 틀리면 401을 반환한다")
        void wrongPassword_returns401() throws Exception {
            given(authUseCase.linkGoogleWithPassword(anyString(), anyString()))
                    .willThrow(new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS));

            mockMvc.perform(post("/v1/auth/google/link")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"id_token\":\"idToken\",\"password\":\"wrongPassword\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("비밀번호가 비어 있으면 400을 반환한다")
        void blankPassword_returns400() throws Exception {
            mockMvc.perform(post("/v1/auth/google/link")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"id_token\":\"idToken\",\"password\":\"\"}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("POST /v1/auth/logout")
    class Logout {

        @Test
        @DisplayName("인증된 사용자가 로그아웃하면 200을 반환한다")
        void success() throws Exception {
            given(jwtProvider.validateToken(anyString())).willReturn(false);
            willDoNothing().given(authUseCase).logout(anyString(), any(UUID.class));

            mockMvc.perform(post("/v1/auth/logout")
                            .header("Authorization", "Bearer accessToken")
                            .with(user(new CustomUserDetails(testUserId, "USER"))))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("POST /v1/auth/password-reset")
    class PasswordReset {

        @Test
        @DisplayName("이메일 입력 시 200을 반환한다")
        void success() throws Exception {
            willDoNothing().given(authUseCase).requestPasswordReset(any());

            mockMvc.perform(post("/v1/auth/password-reset")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"test@example.com\"}"))
                    .andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("POST /v1/auth/password-reset/confirm")
    class PasswordResetConfirm {

        @Test
        @DisplayName("올바른 OTP와 새 비밀번호로 요청하면 200을 반환한다")
        void success() throws Exception {
            willDoNothing().given(authUseCase).confirmPasswordReset(any());

            mockMvc.perform(post("/v1/auth/password-reset/confirm")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"test@example.com\",\"code\":\"123456\",\"new_password\":\"newPassword123!\"}"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("잘못된 OTP면 400을 반환한다")
        void wrongOtp_returns400() throws Exception {
            willThrow(new BusinessException(ErrorCode.AUTH_PASSWORD_RESET_TOKEN_INVALID))
                    .given(authUseCase).confirmPasswordReset(any());

            mockMvc.perform(post("/v1/auth/password-reset/confirm")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"test@example.com\",\"code\":\"999999\",\"new_password\":\"newPassword123!\"}"))
                    .andExpect(status().isBadRequest());
        }
    }
}
