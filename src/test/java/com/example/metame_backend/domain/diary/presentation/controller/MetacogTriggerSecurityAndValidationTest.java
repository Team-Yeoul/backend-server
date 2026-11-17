package com.example.metame_backend.domain.diary.presentation.controller;

import com.example.metame_backend.domain.diary.application.port.in.MetacogTriggerUseCase;
import com.example.metame_backend.domain.diary.domain.MetacogDomain;
import com.example.metame_backend.domain.diary.domain.MetacogTrigger;
import com.example.metame_backend.domain.diary.domain.TriggerStatus;
import com.example.metame_backend.domain.diary.presentation.dto.base.MetacogTriggerDto;
import com.example.metame_backend.domain.diary.presentation.dto.request.CreateMetacogTriggerRequest;
import com.example.metame_backend.domain.diary.presentation.dto.request.SubmitMetacogTriggerResultRequest;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogDeviationsResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse;
import com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerResponse;
import com.example.metame_backend.global.config.SecurityConfig;
import com.example.metame_backend.global.security.CustomUserDetails;
import com.example.metame_backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 실제 AuthorizationFilter(JWT 검증·블랙리스트)와 SecurityConfig를 거쳐 인증 경계를 검증하고,
 * 요청 DTO의 경계값·잘못된 형식·예외 응답을 검증한다.
 */
@Import(SecurityConfig.class)
@TestPropertySource(properties = {"metame.cors.allowed-origin-patterns=http://localhost:3000", "spring.jackson.property-naming-strategy=SNAKE_CASE", "spring.jackson.default-property-inclusion=non_null"})
@WebMvcTest(controllers = MetacogTriggerController.class)
@DisplayName("MetacogTriggerController 보안·요청 경계값 테스트")
class MetacogTriggerSecurityAndValidationTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.example.metame_backend.domain.user.application.port.in.ConsentUseCase consentUseCase;


    @Autowired MockMvc mockMvc;

    @MockitoBean MetacogTriggerUseCase useCase;
    @MockitoBean JwtProvider jwtProvider;
    @MockitoBean StringRedisTemplate redisTemplate;

    private final UUID userId = UUID.randomUUID();
    private final UUID recordId = UUID.randomUUID();
    private final UUID triggerId = UUID.randomUUID();
    private static final String TOKEN = "access-token";

    private MetacogTriggerDto dto(TriggerStatus status) {
        return MetacogTriggerDto.from(MetacogTrigger.builder()
                .triggerId(triggerId).recordId(recordId).domain(MetacogDomain.STUDY).status(status)
                .predictedScore(80.0).predictedTimeMin(60.0).predictedSatisfaction(70.0).build());
    }

    private void validBearerToken() {
        given(jwtProvider.validateToken(TOKEN)).willReturn(true);
        given(jwtProvider.isAccessToken(TOKEN)).willReturn(true);
        given(jwtProvider.getUserIdFromToken(TOKEN)).willReturn(userId);
        given(jwtProvider.getRoleFromToken(TOKEN)).willReturn("USER");
        given(redisTemplate.hasKey(anyString())).willReturn(false);
    }

    private String createBody(String score, String time, String sat) {
        return "{\"record_id\":\"" + recordId + "\",\"domain\":\"STUDY\","
                + "\"predicted_score\":" + score + ",\"predicted_time_min\":" + time
                + ",\"predicted_satisfaction\":" + sat + "}";
    }

    private ResultActions createWith(String body) throws Exception {
        return mockMvc.perform(post("/v1/metacog-triggers")
                .contentType(MediaType.APPLICATION_JSON)
                .with(user(new CustomUserDetails(userId, "USER")))
                .content(body));
    }

    @Nested
    @DisplayName("인증 경계 (실제 AuthorizationFilter)")
    class Authentication {

        @Test
        @DisplayName("토큰 없이 조회하면 401이고 유스케이스를 호출하지 않는다")
        void noToken_deviations_401() throws Exception {
            mockMvc.perform(get("/v1/metacog-triggers/deviations"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                    .andExpect(jsonPath("$.resolution").exists());
            verify(useCase, never()).getMetacogDeviations(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("모든 엔드포인트는 토큰 없으면 401이다")
        void noToken_allEndpoints_401() throws Exception {
            mockMvc.perform(post("/v1/metacog-triggers").contentType(MediaType.APPLICATION_JSON)
                            .content(createBody("80", "60", "70")))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(patch("/v1/metacog-triggers/{id}/result", triggerId).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"actual_score\":1,\"actual_time_min\":1,\"actual_satisfaction\":1}"))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get("/v1/metacog-triggers/{id}/report", triggerId))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get("/v1/metacog-triggers/deviations"))
                    .andExpect(status().isUnauthorized());
            verify(useCase, never()).createMetacogTrigger(any(), any());
            verify(useCase, never()).submitMetacogTriggerResult(any(), any(), any());
            verify(useCase, never()).getMetacogTriggerReport(any(), any());
        }

        @Test
        @DisplayName("서명이 검증되지 않는 토큰이면 401이다")
        void invalidSignature_401() throws Exception {
            given(jwtProvider.validateToken("forged")).willReturn(false);

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer forged"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_ACCESS_TOKEN_INVALID"));
            verify(useCase, never()).getMetacogDeviations(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("리프레시 토큰을 액세스 토큰 자리에 쓰면 401이다")
        void refreshTokenAsAccess_401() throws Exception {
            given(jwtProvider.validateToken(TOKEN)).willReturn(true);
            given(jwtProvider.isAccessToken(TOKEN)).willReturn(false);

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_TOKEN_TYPE_MISMATCH"))
                    .andExpect(jsonPath("$.resolution").value(org.hamcrest.Matchers.containsString("재발급")));
            verify(useCase, never()).getMetacogDeviations(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("블랙리스트(로그아웃된) 액세스 토큰이면 401이다")
        void blacklistedToken_401() throws Exception {
            given(jwtProvider.validateToken(TOKEN)).willReturn(true);
            given(jwtProvider.isAccessToken(TOKEN)).willReturn(true);
            given(redisTemplate.hasKey("BL:" + TOKEN)).willReturn(true);

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_TOKEN_REVOKED"));
            verify(useCase, never()).getMetacogDeviations(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Bearer 접두어가 없으면 401이다")
        void missingBearerPrefix_401() throws Exception {
            validBearerToken();

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, TOKEN))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("유효한 토큰이면 토큰의 userId가 유스케이스에 전달된다")
        void validToken_passesUserIdFromToken() throws Exception {
            validBearerToken();
            given(useCase.getMetacogDeviations(any(), any(), any(), any(), any(), any())).willReturn(new MetacogDeviationsResponse(null, null, java.util.List.of()));

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isOk());

            ArgumentCaptor<UUID> captor = ArgumentCaptor.forClass(UUID.class);
            verify(useCase).getMetacogDeviations(captor.capture(), any(), any(), any(), any(), any());
            assertThat(captor.getValue()).isEqualTo(userId);
        }

        @Test
        @DisplayName("Redis 장애 시 500 AUTH_STORE_UNAVAILABLE로 거부하고 유스케이스를 호출하지 않는다(fail-closed)")
        void redisDown_failsClosed() throws Exception {
            given(jwtProvider.validateToken(TOKEN)).willReturn(true);
            given(jwtProvider.isAccessToken(TOKEN)).willReturn(true);
            given(jwtProvider.getUserIdFromToken(TOKEN)).willReturn(userId);
            given(jwtProvider.getRoleFromToken(TOKEN)).willReturn("USER");
            given(redisTemplate.hasKey(anyString())).willThrow(new RuntimeException("redis down"));

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("AUTH_STORE_UNAVAILABLE"))
                    .andExpect(jsonPath("$.resolution").value(org.hamcrest.Matchers.containsString("잠시 후")));
            verify(useCase, never()).getMetacogDeviations(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("만료된 액세스 토큰이면 AUTH_ACCESS_TOKEN_EXPIRED와 재발급 안내를 준다")
        void expiredToken_401WithRefreshHint() throws Exception {
            given(jwtProvider.validateToken("old")).willReturn(false);
            given(jwtProvider.isExpiredToken("old")).willReturn(true);

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer old"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_ACCESS_TOKEN_EXPIRED"))
                    .andExpect(jsonPath("$.resolution").value(org.hamcrest.Matchers.containsString("/v1/auth/token/refresh")));
        }

        @Test
        @DisplayName("인증이 필요 없는 공개 API는 잘못된 토큰이 있어도 막히지 않는다")
        void publicEndpoint_ignoresBadToken() throws Exception {
            given(jwtProvider.validateToken("forged")).willReturn(false);

            // 공개 경로는 인증 없이 통과한다. 이 테스트 컨텍스트에는 핸들러가 없으므로 401이 아니라 404여야 한다.
            mockMvc.perform(get("/v1/auth/login").header(HttpHeaders.AUTHORIZATION, "Bearer forged"))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("검증 실패 메시지(한글, 필드명 포함)")
    class ValidationMessages {

        @Test
        @DisplayName("예상 점수가 범위를 벗어나면 필드명과 기준을 알려준다")
        void scoreOutOfRange_messageNamesField() throws Exception {
            validBearerToken();

            mockMvc.perform(post("/v1/metacog-triggers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
                            .content(createBody("100.5", "60", "70")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("predicted_score(예상 점수)는 100 이하")));
        }

        @Test
        @DisplayName("영역 값이 잘못되면 400을 준다")
        void invalidDomainBody_400() throws Exception {
            validBearerToken();

            mockMvc.perform(post("/v1/metacog-triggers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
                            .content("{\"record_id\":\"" + recordId + "\",\"domain\":\"NOPE\","
                                    + "\"predicted_score\":80,\"predicted_time_min\":60,\"predicted_satisfaction\":70}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("요청 경계값 — 생성 (사전 예측)")
    class CreateBoundaries {

        @ParameterizedTest(name = "점수={0}, 시간={1}, 만족도={2} 는 허용")
        @CsvSource({"0,0,0", "100,1440,100", "0.0,0.0,100.0", "99.999,1439.999,0.001"})
        void inclusiveBounds_accepted(String score, String time, String sat) throws Exception {
            given(useCase.createMetacogTrigger(any(), any())).willReturn(new MetacogTriggerResponse(dto(TriggerStatus.PREDICTED)));

            createWith(createBody(score, time, sat)).andExpect(status().isCreated());
        }

        @ParameterizedTest(name = "점수={0}, 시간={1}, 만족도={2} 는 거부")
        @CsvSource({"-0.0001,60,70", "100.0001,60,70", "80,-0.0001,70", "80,1440.0001,70", "80,60,-0.0001", "80,60,100.0001"})
        void outOfRange_rejected(String score, String time, String sat) throws Exception {
            createWith(createBody(score, time, sat)).andExpect(status().isBadRequest());
            verify(useCase, never()).createMetacogTrigger(any(), any());
        }

        @Test
        @DisplayName("필수 값이 null이면 400이다")
        void nullValue_rejected() throws Exception {
            createWith("{\"record_id\":\"" + recordId + "\",\"domain\":\"STUDY\",\"predicted_score\":null,"
                    + "\"predicted_time_min\":60,\"predicted_satisfaction\":70}").andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("숫자 자리에 문자열이 오면 400이다")
        void stringInNumber_rejected() throws Exception {
            createWith(createBody("\"abc\"", "60", "70")).andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("NaN은 JSON에 없으므로 400이다")
        void nan_rejected() throws Exception {
            createWith(createBody("NaN", "60", "70")).andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("무한대(1e999)는 DecimalMax 위반으로 400이다")
        void infinity_rejected() throws Exception {
            createWith(createBody("1e999", "60", "70")).andExpect(status().isBadRequest());
            verify(useCase, never()).createMetacogTrigger(any(), any());
        }

        @ParameterizedTest(name = "domain={0} 은 거부")
        @ValueSource(strings = {"study", "UNKNOWN", "", "STUDY,WORK"})
        void invalidDomain_rejected(String domain) throws Exception {
            createWith("{\"record_id\":\"" + recordId + "\",\"domain\":\"" + domain + "\","
                    + "\"predicted_score\":80,\"predicted_time_min\":60,\"predicted_satisfaction\":70}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("record_id 형식이 UUID가 아니면 400이다")
        void invalidRecordId_rejected() throws Exception {
            createWith("{\"record_id\":\"not-a-uuid\",\"domain\":\"STUDY\","
                    + "\"predicted_score\":80,\"predicted_time_min\":60,\"predicted_satisfaction\":70}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("상태·소유자를 본문으로 보내도 무시되고 유스케이스에는 예측 필드만 전달된다(대량 할당 방지)")
        void massAssignment_ignored() throws Exception {
            given(useCase.createMetacogTrigger(any(), any())).willReturn(new MetacogTriggerResponse(dto(TriggerStatus.PREDICTED)));

            createWith("{\"record_id\":\"" + recordId + "\",\"domain\":\"STUDY\",\"status\":\"COMPLETED\","
                    + "\"user_id\":\"" + UUID.randomUUID() + "\",\"actual_score\":99,"
                    + "\"predicted_score\":80,\"predicted_time_min\":60,\"predicted_satisfaction\":70}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.trigger.status").value("PREDICTED"));

            ArgumentCaptor<CreateMetacogTriggerRequest> captor = ArgumentCaptor.forClass(CreateMetacogTriggerRequest.class);
            verify(useCase).createMetacogTrigger(any(), captor.capture());
            assertThat(captor.getValue().predictedScore()).isEqualTo(80.0);
            assertThat(captor.getValue().domain()).isEqualTo(MetacogDomain.STUDY);
        }
    }

    @Nested
    @DisplayName("요청 경계값 — 결과 입력")
    class ResultBoundaries {

        private ResultActions submit(String body) throws Exception {
            return mockMvc.perform(patch("/v1/metacog-triggers/{id}/result", triggerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .with(user(new CustomUserDetails(userId, "USER")))
                    .content(body));
        }

        @ParameterizedTest(name = "실제값 {0},{1},{2} 는 허용")
        @CsvSource({"0,0,0", "100,1440,100"})
        void inclusiveBounds_accepted(String score, String time, String sat) throws Exception {
            given(useCase.submitMetacogTriggerResult(any(), any(), any())).willReturn(new MetacogTriggerResponse(dto(TriggerStatus.COMPLETED)));

            submit("{\"actual_score\":" + score + ",\"actual_time_min\":" + time + ",\"actual_satisfaction\":" + sat + "}")
                    .andExpect(status().isOk());
        }

        @ParameterizedTest(name = "실제값 {0},{1},{2} 는 거부")
        @CsvSource({"-1,0,0", "101,0,0", "0,-1,0", "0,1441,0", "0,0,-1", "0,0,101"})
        void outOfRange_rejected(String score, String time, String sat) throws Exception {
            submit("{\"actual_score\":" + score + ",\"actual_time_min\":" + time + ",\"actual_satisfaction\":" + sat + "}")
                    .andExpect(status().isBadRequest());
            verify(useCase, never()).submitMetacogTriggerResult(any(), any(), any());
        }

        @Test
        @DisplayName("실제값 필드가 빠지면 400이다")
        void missingField_rejected() throws Exception {
            submit("{\"actual_score\":50,\"actual_time_min\":60}").andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("경로의 triggerId가 UUID가 아니면 400이다")
        void invalidPathId_rejected() throws Exception {
            mockMvc.perform(patch("/v1/metacog-triggers/{id}/result", "abc")
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(user(new CustomUserDetails(userId, "USER")))
                            .content("{\"actual_score\":50,\"actual_time_min\":60,\"actual_satisfaction\":50}"))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("예외 응답")
    class ExceptionResponses {

        @Test
        @DisplayName("예상치 못한 예외는 500과 INTERNAL_SERVER_ERROR 코드를 반환한다")
        void aiFailure_returns500() throws Exception {
            validBearerToken();
            willThrow(new RuntimeException("bedrock timeout"))
                    .given(useCase).getMetacogTriggerReport(any(), any());

            mockMvc.perform(get("/v1/metacog-triggers/{id}/report", triggerId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
        }

        @Test
        @DisplayName("리포트 응답에 내부 예외 메시지가 노출되지 않는다")
        void aiFailure_doesNotLeakMessage() throws Exception {
            validBearerToken();
            willThrow(new RuntimeException("secret-internal-detail"))
                    .given(useCase).getMetacogTriggerReport(any(), any());

            mockMvc.perform(get("/v1/metacog-triggers/{id}/report", triggerId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(
                            org.hamcrest.Matchers.containsString("secret-internal-detail"))));
        }

        @Test
        @DisplayName("domain을 생략한 조회는 전체 영역(null)으로 전달된다")
        void deviations_noDomain_passesNull() throws Exception {
            validBearerToken();
            given(useCase.getMetacogDeviations(any(), any(), any(), any(), any(), any())).willReturn(new MetacogDeviationsResponse(null, null, java.util.List.of()));

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isOk());
            verify(useCase).getMetacogDeviations(any(), org.mockito.ArgumentMatchers.isNull(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("domain 파라미터가 소문자면 400이다(열거형은 대소문자 구분)")
        void deviations_lowercaseDomain_400() throws Exception {
            validBearerToken();

            mockMvc.perform(get("/v1/metacog-triggers/deviations").param("domain", "study")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isBadRequest());
            verify(useCase, never()).getMetacogDeviations(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("존재하지 않는 리포트 트리거는 404이고 AI를 호출하지 않아도 된다")
        void reportNotFound_404() throws Exception {
            validBearerToken();
            willThrow(new com.example.metame_backend.global.exception.BusinessException(
                    com.example.metame_backend.global.exception.ErrorCode.METACOG_TRIGGER_NOT_FOUND))
                    .given(useCase).getMetacogTriggerReport(any(), any());

            mockMvc.perform(get("/v1/metacog-triggers/{id}/report", triggerId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("METACOG_TRIGGER_NOT_FOUND"));
        }
    }

    @Nested
    @DisplayName("영역별 조회 파라미터·응답 형식·리포트 출처")
    class QueryParamsAndResponseShape {

        @Test
        @DisplayName("from/to/page/size 파라미터가 유스케이스에 그대로 전달된다")
        void paramsPassedThrough() throws Exception {
            validBearerToken();
            given(useCase.getMetacogDeviations(any(), any(), any(), any(), any(), any()))
                    .willReturn(new MetacogDeviationsResponse(null, null, java.util.List.of()));

            mockMvc.perform(get("/v1/metacog-triggers/deviations")
                            .param("domain", "WORK").param("from", "2026-08-19").param("to", "2026-11-16")
                            .param("page", "2").param("size", "25")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isOk());

            verify(useCase).getMetacogDeviations(userId, MetacogDomain.WORK,
                    java.time.LocalDate.parse("2026-08-19"), java.time.LocalDate.parse("2026-11-16"), 2, 25);
        }

        @Test
        @DisplayName("날짜 형식이 잘못되면 400이다")
        void invalidDate_400() throws Exception {
            validBearerToken();

            mockMvc.perform(get("/v1/metacog-triggers/deviations").param("from", "2026-13-01")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isBadRequest());
            verify(useCase, never()).getMetacogDeviations(any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("size가 숫자가 아니면 400이다")
        void nonNumericSize_400() throws Exception {
            validBearerToken();

            mockMvc.perform(get("/v1/metacog-triggers/deviations").param("size", "abc")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("응답의 기간은 ISO 날짜 문자열이고 페이지 메타데이터가 snake_case로 나간다")
        void responseShape() throws Exception {
            validBearerToken();
            MetacogDeviationsResponse.DomainSeries series = new MetacogDeviationsResponse.DomainSeries(
                    MetacogDomain.STUDY, 3, java.util.List.of(), java.util.List.of(),
                    new MetacogDeviationsResponse.PageInfo(1, 10, 3, 1));
            given(useCase.getMetacogDeviations(any(), any(), any(), any(), any(), any()))
                    .willReturn(new MetacogDeviationsResponse(
                            java.time.LocalDate.parse("2026-11-01"), java.time.LocalDate.parse("2026-11-16"),
                            java.util.List.of(series)));

            mockMvc.perform(get("/v1/metacog-triggers/deviations").header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.from").value("2026-11-01"))
                    .andExpect(jsonPath("$.to").value("2026-11-16"))
                    .andExpect(jsonPath("$.domains[0].completed_count").value(3))
                    .andExpect(jsonPath("$.domains[0].page.number").value(1))
                    .andExpect(jsonPath("$.domains[0].page.size").value(10))
                    .andExpect(jsonPath("$.domains[0].page.total_elements").value(3))
                    .andExpect(jsonPath("$.domains[0].page.total_pages").value(1));
        }

        @Test
        @DisplayName("AI 실패로 대체된 리포트는 200이고 insight_source가 FALLBACK이다")
        void reportFallback_200WithSource() throws Exception {
            validBearerToken();
            given(useCase.getMetacogTriggerReport(any(), any()))
                    .willReturn(new com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse(
                            dto(TriggerStatus.COMPLETED),
                            new com.example.metame_backend.domain.diary.presentation.dto.base.MetacogDeviationDto(10.0, 25.0, -10.0),
                            "대체 문구",
                            com.example.metame_backend.domain.diary.presentation.dto.response.MetacogTriggerReportResponse.InsightSource.FALLBACK));

            mockMvc.perform(get("/v1/metacog-triggers/{id}/report", triggerId).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.insight_source").value("FALLBACK"))
                    .andExpect(jsonPath("$.insight").value("대체 문구"));
        }
    }
}
