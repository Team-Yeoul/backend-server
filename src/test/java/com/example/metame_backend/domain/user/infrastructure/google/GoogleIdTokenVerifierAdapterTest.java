package com.example.metame_backend.domain.user.infrastructure.google;

import com.example.metame_backend.domain.user.application.port.out.GoogleIdTokenVerifierPort.GoogleIdentity;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

@DisplayName("GoogleIdTokenVerifierAdapter 클레임 검증")
class GoogleIdTokenVerifierAdapterTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final GoogleIdTokenVerifierAdapter adapter =
            new GoogleIdTokenVerifierAdapter(mock(RestTemplate.class), "web-client,ios-client");

    private JsonNode claims(String aud, String iss, String email, String emailVerified) throws Exception {
        return objectMapper.readTree("""
                {"aud": "%s", "iss": "%s", "sub": "123", "email": "%s", "email_verified": "%s", "name": "테스터"}
                """.formatted(aud, iss, email, emailVerified));
    }

    @Test
    @DisplayName("허용된 aud, iss, 인증된 이메일이면 신원 정보를 반환한다")
    void validClaims_returnIdentity() throws Exception {
        GoogleIdentity identity = adapter.toIdentity(
                claims("ios-client", "https://accounts.google.com", "a@gmail.com", "true"));

        assertThat(identity).isEqualTo(new GoogleIdentity("123", "a@gmail.com", "테스터"));
    }

    @Test
    @DisplayName("다른 앱의 클라이언트 ID(aud)로 발급된 토큰은 거부한다")
    void otherAudience_rejected() throws Exception {
        assertInvalid(claims("someone-else", "accounts.google.com", "a@gmail.com", "true"));
    }

    @Test
    @DisplayName("Google 발급자가 아니면 거부한다")
    void wrongIssuer_rejected() throws Exception {
        assertInvalid(claims("web-client", "https://evil.example.com", "a@gmail.com", "true"));
    }

    @Test
    @DisplayName("이메일이 인증되지 않았으면 거부한다")
    void unverifiedEmail_rejected() throws Exception {
        assertInvalid(claims("web-client", "accounts.google.com", "a@gmail.com", "false"));
    }

    @Test
    @DisplayName("Google이 4xx로 거부한 토큰은 AUTH_INVALID_GOOGLE_TOKEN(401)이다")
    void googleRejects4xx_isInvalid() {
        assertRejectedWith(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request", null, null, null),
                ErrorCode.AUTH_INVALID_GOOGLE_TOKEN);
    }

    @Test
    @DisplayName("Google이 5xx로 응답한 형식 깨진 토큰도 AUTH_INVALID_GOOGLE_TOKEN(401)이다")
    void googleRejects5xx_isInvalid() {
        assertRejectedWith(HttpServerErrorException.create(HttpStatus.INTERNAL_SERVER_ERROR, "ISE", null, null, null),
                ErrorCode.AUTH_INVALID_GOOGLE_TOKEN);
    }

    @Test
    @DisplayName("Google에 연결할 수 없으면 INTERNAL_SERVER_ERROR이다")
    void networkFailure_isInternalError() {
        assertRejectedWith(new ResourceAccessException("timeout"), ErrorCode.INTERNAL_SERVER_ERROR);
    }

    private void assertRejectedWith(RuntimeException failure, ErrorCode expected) {
        RestTemplate rest = mock(RestTemplate.class);
        given(rest.getForObject(anyString(), eq(JsonNode.class), any(Object[].class))).willThrow(failure);
        GoogleIdTokenVerifierAdapter verifier = new GoogleIdTokenVerifierAdapter(rest, "web-client");

        assertThatThrownBy(() -> verifier.verify("token"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode()).isEqualTo(expected));
    }

    private void assertInvalid(JsonNode claims) {
        assertThatThrownBy(() -> adapter.toIdentity(claims))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(ErrorCode.AUTH_INVALID_GOOGLE_TOKEN));
    }
}
