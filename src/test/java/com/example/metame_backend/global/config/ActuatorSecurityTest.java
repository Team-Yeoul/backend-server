package com.example.metame_backend.global.config;

import com.example.metame_backend.domain.user.application.port.in.AuthUseCase;
import com.example.metame_backend.domain.user.application.port.in.ConsentUseCase;
import com.example.metame_backend.domain.user.presentation.controller.AuthController;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 액추에이터 노출 범위 검증: /actuator/health만 공개하고 나머지는 인증 없이 접근할 수 없어야 한다.
@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000"})
@WebMvcTest(controllers = AuthController.class)
@DisplayName("Actuator 보안 설정 테스트")
class ActuatorSecurityTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean AuthUseCase authUseCase;
    @MockitoBean ConsentUseCase consentUseCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    @Test
    @DisplayName("헬스체크 경로는 인증 없이 접근할 수 있다 (인증 거부 응답이 아니다)")
    void health_isPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isNotIn(401, 403));
    }

    @Test
    @DisplayName("헬스체크 외 액추에이터 경로는 인증 없이 접근하면 401이다")
    void otherActuatorPaths_requireAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/beans")).andExpect(status().isUnauthorized());
    }
}
